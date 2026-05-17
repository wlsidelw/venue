from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path


@dataclass(slots=True)
class OCRWord:
    # Word-level geometry is useful when you later want to highlight text regions
    # or compare multiple OCR runs beyond the plain extracted string.
    text: str
    confidence: float
    left: int
    top: int
    width: int
    height: int

    def to_dict(self) -> dict[str, object]:
        return {
            "text": self.text,
            "confidence": round(self.confidence, 2),
            "left": self.left,
            "top": self.top,
            "width": self.width,
            "height": self.height,
        }


@dataclass(slots=True)
class OCRExtraction:
    # This single object carries everything the CLI and the web UI need to render
    # a result page without recomputing any OCR details.
    source_image: Path
    language: str
    psm: int
    oem: int
    preprocess_mode: str
    raw_text: str
    normalized_text: str
    lines: list[str]
    average_confidence: float | None
    words: list[OCRWord]
    entities: dict[str, list[str]]
    key_value_pairs: dict[str, str]
    normalized_fields: dict[str, str]

    def to_dict(self, *, include_words: bool = False) -> dict[str, object]:
        payload: dict[str, object] = {
            "source_image": str(self.source_image),
            "language": self.language,
            "preprocessing": {
                "mode": self.preprocess_mode,
                "applied": self.preprocess_mode != "none",
            },
            "tesseract": {
                "psm": self.psm,
                "oem": self.oem,
            },
            "summary": {
                "line_count": len(self.lines),
                "word_count": len(self.words),
                "average_confidence": (
                    round(self.average_confidence, 2)
                    if self.average_confidence is not None
                    else None
                ),
            },
            "text": {
                "raw": self.raw_text,
                "normalized": self.normalized_text,
                "lines": self.lines,
            },
            "entities": self.entities,
            "key_value_pairs": self.key_value_pairs,
            "normalized_fields": self.normalized_fields,
        }
        if include_words:
            payload["words"] = [word.to_dict() for word in self.words]
        return payload
