from __future__ import annotations

import re


EMAIL_RE = re.compile(r"\b[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[A-Za-z]{2,}\b")
URL_RE = re.compile(r"\b(?:https?://|www\.)[^\s]+", re.IGNORECASE)
PHONE_RE = re.compile(
    r"(?<!\d)(?:\+?\d{1,3}[-.\s]?)?(?:\(?\d{2,4}\)?[-.\s]?){2,3}\d{4}(?!\d)"
)
BUSINESS_NUMBER_RE = re.compile(r"\b\d{3}-\d{2}-\d{5}\b")
AMOUNT_RE = re.compile(
    r"(?:\b(?:USD|EUR|JPY|KRW|GBP|CNY|CAD|AUD|SGD|HKD|NTD)\b\s?\d[\d,]*(?:\.\d+)?"
    r"|(?:\u20a9|\$|\u00a5|\u20ac)\s?\d[\d,]*(?:\.\d+)?"
    r"|\b\d[\d,]*(?:\.\d+)?\s?(?:won|krw|usd|eur|jpy|\uc6d0)\b)",
    re.IGNORECASE,
)
DATE_PATTERNS = [
    re.compile(r"\b\d{4}[./-]\d{1,2}[./-]\d{1,2}\b"),
    re.compile(r"\b\d{1,2}[./-]\d{1,2}[./-]\d{2,4}\b"),
    re.compile(r"\b\d{4}\s*\ub144\s*\d{1,2}\s*\uc6d4\s*\d{1,2}\s*\uc77c\b"),
]

CANONICAL_LABELS = {
    "name": ["name", "fullname", "\uc774\ub984", "\uc131\uba85", "\ub2f4\ub2f9\uc790"],
    "phone": [
        "phone",
        "tel",
        "telephone",
        "mobile",
        "contact",
        "\uc804\ud654",
        "\uc804\ud654\ubc88\ud638",
        "\ud734\ub300\ud3f0",
        "\uc5f0\ub77d\ucc98",
    ],
    "email": ["email", "e-mail", "\uba54\uc77c", "\uc774\uba54\uc77c"],
    "company": [
        "company",
        "companyname",
        "organization",
        "\ud68c\uc0ac",
        "\ud68c\uc0ac\uba85",
        "\uc5c5\uccb4\uba85",
        "\uc0c1\ud638",
    ],
    "address": ["address", "addr", "\uc8fc\uc18c"],
    "date": [
        "date",
        "issuedate",
        "createdat",
        "\ub0a0\uc9dc",
        "\uc77c\uc790",
        "\uc791\uc131\uc77c",
    ],
    "amount": [
        "amount",
        "total",
        "price",
        "\uae08\uc561",
        "\ud569\uacc4",
        "\ucd1d\uc561",
        "\uacb0\uc81c\uae08\uc561",
    ],
    "business_number": [
        "bizno",
        "businessnumber",
        "registrationnumber",
        "\uc0ac\uc5c5\uc790\ub4f1\ub85d\ubc88\ud638",
        "\ub4f1\ub85d\ubc88\ud638",
    ],
}
NORMALIZED_ALIAS_MAP = {
    re.sub(r"[^0-9a-z\uac00-\ud7a3]+", "", alias.casefold()): key
    for key, aliases in CANONICAL_LABELS.items()
    for alias in aliases
}


def normalize_text(raw_text: str) -> str:
    normalized_lines: list[str] = []
    blank_open = False

    for line in raw_text.splitlines():
        compact = re.sub(r"[ \t]+", " ", line).strip()
        if compact:
            normalized_lines.append(compact)
            blank_open = False
        elif normalized_lines and not blank_open:
            normalized_lines.append("")
            blank_open = True

    return "\n".join(normalized_lines).strip()


def split_lines(text: str) -> list[str]:
    return [line.strip() for line in text.splitlines() if line.strip()]


def extract_entities(text: str) -> dict[str, list[str]]:
    business_numbers = _dedupe(BUSINESS_NUMBER_RE.findall(text))
    emails = _dedupe(EMAIL_RE.findall(text))
    urls = _dedupe(URL_RE.findall(text))
    dates = _dedupe(match for pattern in DATE_PATTERNS for match in pattern.findall(text))
    amounts = _dedupe(match.strip() for match in AMOUNT_RE.findall(text))

    phones = []
    for match in PHONE_RE.findall(text):
        compact = re.sub(r"\D", "", match)
        if 9 <= len(compact) <= 15 and match not in business_numbers:
            phones.append(match.strip())

    return {
        "emails": emails,
        "phones": _dedupe(phones),
        "urls": urls,
        "dates": dates,
        "amounts": amounts,
        "business_numbers": business_numbers,
    }


def extract_key_value_pairs(lines: list[str]) -> tuple[dict[str, str], dict[str, str]]:
    key_value_pairs: dict[str, str] = {}
    normalized_fields: dict[str, str] = {}

    for line in lines:
        parsed = _split_key_value_line(line)
        if parsed is None:
            continue

        label, value = parsed
        if label not in key_value_pairs:
            key_value_pairs[label] = value

        canonical = canonicalize_label(label)
        if canonical and canonical not in normalized_fields:
            normalized_fields[canonical] = value

    return key_value_pairs, normalized_fields


def canonicalize_label(label: str) -> str | None:
    normalized = re.sub(r"[^0-9a-z\uac00-\ud7a3]+", "", label.casefold())
    return NORMALIZED_ALIAS_MAP.get(normalized)


def _split_key_value_line(line: str) -> tuple[str, str] | None:
    for separator in (":", "\uff1a", "|"):
        if separator not in line:
            continue
        label, value = (part.strip() for part in line.split(separator, 1))
        if _looks_like_label(label) and value:
            return label, value

    for separator in (" - ", " \u2013 ", " \u2014 "):
        if separator not in line:
            continue
        label, value = (part.strip() for part in line.split(separator, 1))
        if value and canonicalize_label(label):
            return label, value

    chunks = line.split(maxsplit=1)
    if len(chunks) == 2 and canonicalize_label(chunks[0]):
        return chunks[0].strip(), chunks[1].strip()

    return None


def _looks_like_label(label: str) -> bool:
    compact = label.strip(" -:|")
    if not compact or len(compact) > 32:
        return False
    if any(token in compact.lower() for token in ("http", "www", "@")):
        return False

    digits = sum(character.isdigit() for character in compact)
    return digits <= max(2, len(compact) // 3)


def _dedupe(values) -> list[str]:
    seen: set[str] = set()
    unique: list[str] = []
    for value in values:
        item = value.strip()
        if not item:
            continue
        if item in seen:
            continue
        seen.add(item)
        unique.append(item)
    return unique
