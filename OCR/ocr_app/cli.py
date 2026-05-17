from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

from .preprocess import DEFAULT_PREPROCESSING_MODE, PREPROCESSING_MODES
from .service import analyze_image
from .tesseract import OCRRuntimeError


def build_parser() -> argparse.ArgumentParser:
    # The CLI mirrors the web options so you can compare results in the terminal
    # and in the browser without learning two different interfaces.
    parser = argparse.ArgumentParser(
        description="Extract text and structured entities from an image using Tesseract OCR."
    )
    parser.add_argument("image", help="Path to an input image file.")
    parser.add_argument(
        "--lang",
        default="kor+eng",
        help="Tesseract language set. Example: kor+eng",
    )
    parser.add_argument(
        "--psm",
        type=int,
        default=6,
        help="Tesseract page segmentation mode. Default: 6",
    )
    parser.add_argument(
        "--oem",
        type=int,
        default=3,
        help="Tesseract OCR engine mode. Default: 3",
    )
    parser.add_argument(
        "--preprocess",
        choices=sorted(PREPROCESSING_MODES),
        default=DEFAULT_PREPROCESSING_MODE,
        help="Image preprocessing mode to run before OCR. Default: none",
    )
    parser.add_argument(
        "--output",
        type=Path,
        help="Optional JSON output file path.",
    )
    parser.add_argument(
        "--include-words",
        action="store_true",
        help="Include word-level boxes and confidence scores in the JSON output.",
    )
    parser.add_argument(
        "--compact",
        action="store_true",
        help="Print compact JSON without indentation.",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)

    try:
        extraction = analyze_image(
            args.image,
            lang=args.lang,
            psm=args.psm,
            oem=args.oem,
            preprocess=args.preprocess,
        )
    except (FileNotFoundError, RuntimeError, ValueError, OCRRuntimeError) as error:
        print(f"error: {error}", file=sys.stderr)
        return 1

    payload = extraction.to_dict(include_words=args.include_words)
    json_text = json.dumps(
        payload,
        ensure_ascii=False,
        indent=None if args.compact else 2,
    )

    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(f"{json_text}\n", encoding="utf-8")
    else:
        print(json_text)

    return 0
