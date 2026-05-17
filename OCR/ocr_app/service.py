from __future__ import annotations

from pathlib import Path

from .models import OCRExtraction
from .preprocess import DEFAULT_PREPROCESSING_MODE, PreparedImage, normalize_preprocessing_mode
from .text_parsers import (
    extract_entities,
    extract_key_value_pairs,
    normalize_text,
    split_lines,
)
from .tesseract import average_confidence, extract_text, extract_words


def analyze_image(
    image_path: str | Path,
    *,
    lang: str = "kor+eng",
    psm: int = 6,
    oem: int = 3,
    preprocess: str = DEFAULT_PREPROCESSING_MODE,
) -> OCRExtraction:
    # The service exposes one shared OCR flow so both the CLI and the web server
    # behave the same way for the same image and settings.
    source_image = Path(image_path).expanduser().resolve()
    if not source_image.exists():
        raise FileNotFoundError(f"Image file was not found: {source_image}")
    if not source_image.is_file():
        raise ValueError(f"Expected a file path, got: {source_image}")

    preprocess_mode = normalize_preprocessing_mode(preprocess)

    # Preprocessing is optional, but wrapping it in a context manager keeps the
    # lifetime of any temporary processed image tightly scoped to this request.
    with PreparedImage(source_image, mode=preprocess_mode) as image_for_ocr:
        raw_text = extract_text(image_for_ocr, lang=lang, psm=psm, oem=oem)
        words = extract_words(image_for_ocr, lang=lang, psm=psm, oem=oem)

    normalized_text = normalize_text(raw_text)
    lines = split_lines(normalized_text)
    entities = extract_entities(normalized_text)
    key_value_pairs, normalized_fields = extract_key_value_pairs(lines)

    return OCRExtraction(
        source_image=source_image,
        language=lang,
        psm=psm,
        oem=oem,
        preprocess_mode=preprocess_mode,
        raw_text=raw_text,
        normalized_text=normalized_text,
        lines=lines,
        average_confidence=average_confidence(words),
        words=words,
        entities=entities,
        key_value_pairs=key_value_pairs,
        normalized_fields=normalized_fields,
    )
