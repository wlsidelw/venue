from __future__ import annotations

import csv
import io
import shutil
import subprocess
from pathlib import Path

from .models import OCRWord


class OCRRuntimeError(RuntimeError):
    """Raised when Tesseract is unavailable or OCR execution fails."""


def ensure_tesseract_available() -> None:
    if shutil.which("tesseract") is None:
        raise OCRRuntimeError(
            "Tesseract was not found on PATH. Install Tesseract and try again."
        )


def extract_text(image_path: Path, *, lang: str, psm: int, oem: int) -> str:
    return _run_tesseract(
        image_path,
        lang=lang,
        psm=psm,
        oem=oem,
    ).strip()


def extract_words(image_path: Path, *, lang: str, psm: int, oem: int) -> list[OCRWord]:
    tsv_output = _run_tesseract(
        image_path,
        lang=lang,
        psm=psm,
        oem=oem,
        output_format="tsv",
    )
    return parse_tsv_output(tsv_output)


def parse_tsv_output(tsv_output: str) -> list[OCRWord]:
    reader = csv.DictReader(io.StringIO(tsv_output), delimiter="\t")
    words: list[OCRWord] = []

    for row in reader:
        text = (row.get("text") or "").strip()
        conf_value = (row.get("conf") or "").strip()
        if not text or not conf_value:
            continue

        try:
            confidence = float(conf_value)
        except ValueError:
            continue

        if confidence < 0:
            continue

        words.append(
            OCRWord(
                text=text,
                confidence=confidence,
                left=int(row.get("left", 0) or 0),
                top=int(row.get("top", 0) or 0),
                width=int(row.get("width", 0) or 0),
                height=int(row.get("height", 0) or 0),
            )
        )

    return words


def average_confidence(words: list[OCRWord]) -> float | None:
    if not words:
        return None
    total = sum(word.confidence for word in words)
    return total / len(words)


def _run_tesseract(
    image_path: Path,
    *,
    lang: str,
    psm: int,
    oem: int,
    output_format: str | None = None,
) -> str:
    ensure_tesseract_available()

    command = [
        "tesseract",
        str(image_path),
        "stdout",
        "-l",
        lang,
        "--psm",
        str(psm),
        "--oem",
        str(oem),
    ]
    if output_format:
        command.append(output_format)

    completed = subprocess.run(
        command,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )

    if completed.returncode != 0:
        stderr = completed.stderr.strip()
        raise OCRRuntimeError(stderr or "Tesseract execution failed.")

    return completed.stdout

