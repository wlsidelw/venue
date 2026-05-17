from __future__ import annotations

import argparse
import html
import json
import mimetypes
import os
import tempfile
from contextlib import AbstractContextManager
from dataclasses import dataclass
from email.parser import BytesParser
from email.policy import default
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs

from .preprocess import (
    DEFAULT_PREPROCESSING_MODE,
    PREPROCESSING_MODES,
    normalize_preprocessing_mode,
)
from .service import analyze_image
from .tesseract import OCRRuntimeError


MAX_UPLOAD_BYTES = 20 * 1024 * 1024
DEFAULT_HOST = "127.0.0.1"
DEFAULT_PORT = 8000
ALLOWED_SUFFIXES = {
    ".png",
    ".jpg",
    ".jpeg",
    ".bmp",
    ".tif",
    ".tiff",
    ".webp",
    ".gif",
}


@dataclass(slots=True)
class UploadedFile:
    # The request parser only keeps the fields the OCR service actually needs.
    field_name: str
    filename: str
    content_type: str
    payload: bytes


def main(argv: list[str] | None = None) -> int:
    # This local server is intentionally lightweight so the baseline OCR project
    # stays easy to run and inspect without a web framework.
    parser = argparse.ArgumentParser(
        description="Run a local web server for uploading scanned image files and extracting OCR JSON."
    )
    parser.add_argument("--host", default=DEFAULT_HOST, help=f"Bind host. Default: {DEFAULT_HOST}")
    parser.add_argument("--port", type=int, default=DEFAULT_PORT, help=f"Bind port. Default: {DEFAULT_PORT}")
    args = parser.parse_args(argv)

    server = ThreadingHTTPServer((args.host, args.port), OCRUploadHandler)
    print(f"OCR upload server running at http://{args.host}:{args.port}")
    print("Press Ctrl+C to stop.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopping server.")
    finally:
        server.server_close()
    return 0


class OCRUploadHandler(BaseHTTPRequestHandler):
    server_version = "OCRUploadHTTP/0.1"

    def do_GET(self) -> None:  # noqa: N802
        if self.path != "/":
            self.send_error(HTTPStatus.NOT_FOUND, "Not Found")
            return
        self._send_html(render_page())

    def do_POST(self) -> None:  # noqa: N802
        if self.path != "/analyze":
            self.send_error(HTTPStatus.NOT_FOUND, "Not Found")
            return

        content_length = self._content_length()
        if content_length is None:
            self.send_error(HTTPStatus.LENGTH_REQUIRED, "Missing Content-Length header")
            return
        if content_length > MAX_UPLOAD_BYTES:
            self.send_error(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, "Upload exceeds 20 MB limit")
            return

        body = self.rfile.read(content_length)

        try:
            # Parse form values before any OCR work so bad requests fail fast.
            fields, uploaded_file = parse_form_payload(
                self.headers.get("Content-Type", ""),
                body,
            )
        except ValueError as error:
            self._send_html(render_page(error_message=str(error)), status=HTTPStatus.BAD_REQUEST)
            return

        if uploaded_file is None or not uploaded_file.payload:
            self._send_html(
                render_page(error_message="Please choose an image file to upload."),
                status=HTTPStatus.BAD_REQUEST,
            )
            return

        lang = (fields.get("lang") or "kor+eng").strip() or "kor+eng"
        include_words = (fields.get("include_words") or "").lower() in {"1", "true", "on", "yes"}
        psm = _safe_int(fields.get("psm"), default=6)
        oem = _safe_int(fields.get("oem"), default=3)
        preprocess_mode = normalize_preprocessing_mode(fields.get("preprocess"))

        try:
            with PersistUpload(uploaded_file) as image_path:
                extraction = analyze_image(
                    image_path,
                    lang=lang,
                    psm=psm,
                    oem=oem,
                    preprocess=preprocess_mode,
                )
        except (OCRRuntimeError, OSError, RuntimeError, ValueError, FileNotFoundError) as error:
            self._send_html(render_page(error_message=str(error)), status=HTTPStatus.BAD_REQUEST)
            return

        payload = extraction.to_dict(include_words=include_words)
        self._send_html(
            render_page(
                result=payload,
                file_label=uploaded_file.filename,
                lang=lang,
                include_words=include_words,
                psm=psm,
                oem=oem,
                preprocess=preprocess_mode,
            )
        )

    def log_message(self, format: str, *args) -> None:  # noqa: A003
        return

    def _content_length(self) -> int | None:
        raw = self.headers.get("Content-Length")
        if raw is None:
            return None
        try:
            return int(raw)
        except ValueError:
            return None

    def _send_html(self, html_text: str, *, status: HTTPStatus = HTTPStatus.OK) -> None:
        encoded = html_text.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(encoded)))
        self.end_headers()
        self.wfile.write(encoded)


def parse_form_payload(content_type: str, body: bytes) -> tuple[dict[str, str], UploadedFile | None]:
    # Supporting both multipart and urlencoded payloads keeps the request parser
    # easy to unit test even without spinning up a browser.
    content_type = content_type.strip()
    if content_type.startswith("multipart/form-data"):
        return _parse_multipart_form_data(content_type, body)
    if content_type.startswith("application/x-www-form-urlencoded"):
        decoded = body.decode("utf-8", errors="replace")
        fields = {key: values[-1] for key, values in parse_qs(decoded, keep_blank_values=True).items()}
        return fields, None
    raise ValueError("Unsupported request format. Use multipart/form-data uploads.")


def _parse_multipart_form_data(content_type: str, body: bytes) -> tuple[dict[str, str], UploadedFile | None]:
    header_bytes = f"Content-Type: {content_type}\r\nMIME-Version: 1.0\r\n\r\n".encode("utf-8")
    message = BytesParser(policy=default).parsebytes(header_bytes + body)
    if not message.is_multipart():
        raise ValueError("The multipart upload could not be parsed.")

    fields: dict[str, str] = {}
    uploaded_file: UploadedFile | None = None

    for part in message.iter_parts():
        if part.get_content_disposition() != "form-data":
            continue

        field_name = part.get_param("name", header="content-disposition") or ""
        filename = part.get_filename()
        payload = part.get_payload(decode=True) or b""

        if filename:
            uploaded_file = UploadedFile(
                field_name=field_name,
                filename=sanitize_filename(filename),
                content_type=part.get_content_type(),
                payload=payload,
            )
            continue

        charset = part.get_content_charset() or "utf-8"
        fields[field_name] = payload.decode(charset, errors="replace")

    return fields, uploaded_file


def sanitize_filename(filename: str) -> str:
    base = os.path.basename(filename.strip()) or "upload"
    clean = "".join(character if character.isalnum() or character in {"-", "_", "."} else "_" for character in base)
    return clean[:128] or "upload"


class PersistUpload(AbstractContextManager[Path]):
    # Uploaded bytes must be written to disk because Tesseract reads files, not
    # in-memory blobs.
    def __init__(self, uploaded_file: UploadedFile) -> None:
        self.uploaded_file = uploaded_file
        self.path: Path | None = None

    def __enter__(self) -> Path:
        suffix = choose_suffix(self.uploaded_file.filename, self.uploaded_file.content_type)
        handle = tempfile.NamedTemporaryFile(delete=False, suffix=suffix)
        try:
            handle.write(self.uploaded_file.payload)
            handle.flush()
        finally:
            handle.close()
        self.path = Path(handle.name)
        return self.path

    def __exit__(self, exc_type, exc, tb) -> None:
        if self.path and self.path.exists():
            self.path.unlink(missing_ok=True)


def choose_suffix(filename: str, content_type: str) -> str:
    suffix = Path(filename).suffix.lower()
    if suffix in ALLOWED_SUFFIXES:
        return suffix
    guessed = mimetypes.guess_extension(content_type or "") or ""
    if guessed.lower() in ALLOWED_SUFFIXES:
        return guessed.lower()
    return ".png"


def render_page(
    *,
    result: dict[str, object] | None = None,
    file_label: str = "",
    lang: str = "kor+eng",
    include_words: bool = False,
    psm: int = 6,
    oem: int = 3,
    preprocess: str = DEFAULT_PREPROCESSING_MODE,
    error_message: str = "",
) -> str:
    # The page shows the latest OCR result beside the form so you can tweak one
    # option at a time and immediately compare outcomes.
    summary_html = ""
    raw_text_html = ""
    json_html = ""
    preprocess_options_html = build_preprocess_options(preprocess)

    if result is not None:
        summary = result.get("summary", {})
        preprocessing = result.get("preprocessing", {})
        text = result.get("text", {})
        summary_html = """
        <section class="panel">
          <h2>Result</h2>
          <div class="stats">
            <div class="stat"><span>File</span><strong>{file_label}</strong></div>
            <div class="stat"><span>Preprocess</span><strong>{preprocess}</strong></div>
            <div class="stat"><span>Lines</span><strong>{line_count}</strong></div>
            <div class="stat"><span>Words</span><strong>{word_count}</strong></div>
            <div class="stat"><span>Avg Confidence</span><strong>{avg_confidence}</strong></div>
          </div>
        </section>
        """.format(
            file_label=escape(file_label),
            preprocess=escape(str(preprocessing.get("mode", DEFAULT_PREPROCESSING_MODE))),
            line_count=escape(str(summary.get("line_count", 0))),
            word_count=escape(str(summary.get("word_count", 0))),
            avg_confidence=escape(str(summary.get("average_confidence", ""))),
        )
        raw_text_html = """
        <section class="panel">
          <h2>Recognized Text</h2>
          <pre>{raw_text}</pre>
        </section>
        """.format(raw_text=escape(str(text.get("normalized", ""))))
        json_html = """
        <section class="panel">
          <h2>Structured JSON</h2>
          <pre>{json_payload}</pre>
        </section>
        """.format(json_payload=escape(json.dumps(result, ensure_ascii=False, indent=2)))

    error_html = ""
    if error_message:
        error_html = """
        <section class="panel error">
          <h2>Error</h2>
          <p>{message}</p>
        </section>
        """.format(message=escape(error_message))

    return f"""<!doctype html>
<html lang="ko">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>OCR Upload Analyzer</title>
  <style>
    :root {{
      color-scheme: light;
      --bg: #eef3f6;
      --card: #ffffff;
      --ink: #163046;
      --muted: #5f7484;
      --line: #d6e0e6;
      --accent: #0d8a72;
      --accent-deep: #0a6756;
      --danger: #b64040;
    }}
    * {{ box-sizing: border-box; }}
    body {{
      margin: 0;
      font-family: "Segoe UI", "Noto Sans KR", sans-serif;
      color: var(--ink);
      background:
        radial-gradient(circle at top left, rgba(13, 138, 114, 0.12), transparent 28%),
        linear-gradient(180deg, #f7fbfc 0%, var(--bg) 100%);
    }}
    main {{
      max-width: 1100px;
      margin: 0 auto;
      padding: 40px 20px 56px;
    }}
    .hero {{
      margin-bottom: 24px;
    }}
    .hero h1 {{
      margin: 0 0 8px;
      font-size: clamp(2rem, 5vw, 3.3rem);
      letter-spacing: -0.03em;
    }}
    .hero p {{
      margin: 0;
      color: var(--muted);
      font-size: 1rem;
      line-height: 1.6;
      max-width: 760px;
    }}
    .layout {{
      display: grid;
      grid-template-columns: minmax(320px, 360px) minmax(0, 1fr);
      gap: 20px;
      align-items: start;
    }}
    .panel {{
      background: var(--card);
      border: 1px solid var(--line);
      border-radius: 22px;
      padding: 22px;
      box-shadow: 0 18px 45px rgba(20, 41, 56, 0.08);
    }}
    .panel h2 {{
      margin: 0 0 18px;
      font-size: 1.1rem;
    }}
    .error {{
      border-color: rgba(182, 64, 64, 0.28);
      background: #fff5f5;
    }}
    form {{
      display: grid;
      gap: 14px;
    }}
    label {{
      display: grid;
      gap: 6px;
      font-size: 0.95rem;
      color: var(--muted);
    }}
    input[type="file"],
    select,
    input[type="text"],
    input[type="number"] {{
      width: 100%;
      border: 1px solid var(--line);
      border-radius: 12px;
      padding: 12px 14px;
      font: inherit;
      color: var(--ink);
      background: #fcfefe;
    }}
    .inline {{
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 12px;
    }}
    .checkbox {{
      display: flex;
      align-items: center;
      gap: 10px;
      color: var(--ink);
    }}
    button {{
      border: none;
      border-radius: 999px;
      padding: 14px 18px;
      font: inherit;
      font-weight: 700;
      color: white;
      background: linear-gradient(135deg, var(--accent) 0%, var(--accent-deep) 100%);
      cursor: pointer;
    }}
    .results {{
      display: grid;
      gap: 20px;
    }}
    .stats {{
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(120px, 1fr));
      gap: 12px;
    }}
    .stat {{
      padding: 14px;
      background: #f6fbfb;
      border: 1px solid var(--line);
      border-radius: 16px;
    }}
    .stat span {{
      display: block;
      margin-bottom: 6px;
      font-size: 0.82rem;
      color: var(--muted);
      text-transform: uppercase;
      letter-spacing: 0.06em;
    }}
    .stat strong {{
      display: block;
      font-size: 1rem;
      word-break: break-word;
    }}
    pre {{
      margin: 0;
      padding: 18px;
      background: #132635;
      color: #d7e7ef;
      border-radius: 18px;
      overflow: auto;
      white-space: pre-wrap;
      word-break: break-word;
      line-height: 1.55;
      font-size: 0.92rem;
    }}
    .hint {{
      margin-top: 10px;
      color: var(--muted);
      font-size: 0.88rem;
      line-height: 1.5;
    }}
    @media (max-width: 860px) {{
      .layout {{
        grid-template-columns: 1fr;
      }}
    }}
  </style>
</head>
<body>
  <main>
    <section class="hero">
      <h1>OCR Upload Analyzer</h1>
      <p>Upload an image file that was already scanned and saved on your computer, then review extracted text and structured JSON right away.</p>
    </section>
    <div class="layout">
      <section class="panel">
        <h2>Upload Image</h2>
        <form method="post" action="/analyze" enctype="multipart/form-data">
          <label>
            Image file
            <input type="file" name="image" accept=".png,.jpg,.jpeg,.bmp,.tif,.tiff,.webp,.gif" required>
          </label>
          <label>
            Languages
            <input type="text" name="lang" value="{escape(lang)}" placeholder="kor+eng">
          </label>
          <label>
            Preprocessing
            <select name="preprocess">
              {preprocess_options_html}
            </select>
          </label>
          <div class="inline">
            <label>
              PSM
              <input type="number" name="psm" value="{psm}" min="0" max="13">
            </label>
            <label>
              OEM
              <input type="number" name="oem" value="{oem}" min="0" max="3">
            </label>
          </div>
          <label class="checkbox">
            <input type="checkbox" name="include_words" {"checked" if include_words else ""}>
            <span>Include word boxes and confidence</span>
          </label>
          <button type="submit">Analyze Uploaded File</button>
        </form>
        <p class="hint">This flow is for uploading image files that already exist on disk, not for connecting to a scanner directly. The upload limit is 20 MB.</p>
      </section>
      <div class="results">
        {error_html}
        {summary_html}
        {raw_text_html}
        {json_html}
      </div>
    </div>
  </main>
</body>
</html>
"""


def escape(value: str) -> str:
    return html.escape(value, quote=True)


def build_preprocess_options(selected_mode: str) -> str:
    normalized_mode = normalize_preprocessing_mode(selected_mode)
    options: list[str] = []

    for mode, description in PREPROCESSING_MODES.items():
        selected = " selected" if mode == normalized_mode else ""
        label = f"{mode} - {description}"
        options.append(f'<option value="{escape(mode)}"{selected}>{escape(label)}</option>')

    return "\n".join(options)


def _safe_int(raw_value: str | None, *, default: int) -> int:
    if raw_value is None or not raw_value.strip():
        return default
    try:
        return int(raw_value)
    except ValueError:
        return default


if __name__ == "__main__":
    raise SystemExit(main())
