import unittest

from ocr_app.text_parsers import (
    canonicalize_label,
    extract_entities,
    extract_key_value_pairs,
    normalize_text,
)


class ParserTests(unittest.TestCase):
    def test_normalize_text_collapses_spacing(self) -> None:
        raw_text = "Name:   Kim Minsu  \n\n  Email: minsu@example.com   \n"
        normalized = normalize_text(raw_text)
        self.assertEqual(normalized, "Name: Kim Minsu\n\nEmail: minsu@example.com")

    def test_extract_entities_finds_common_types(self) -> None:
        text = (
            "Email minsu@example.com Phone 010-1234-5678 "
            "Site https://example.com Date 2026-04-16 "
            "Amount KRW 12,300 Biz 123-45-67890"
        )
        entities = extract_entities(text)

        self.assertEqual(entities["emails"], ["minsu@example.com"])
        self.assertEqual(entities["phones"], ["010-1234-5678"])
        self.assertEqual(entities["urls"], ["https://example.com"])
        self.assertEqual(entities["dates"], ["2026-04-16"])
        self.assertEqual(entities["amounts"], ["KRW 12,300"])
        self.assertEqual(entities["business_numbers"], ["123-45-67890"])

    def test_extract_key_value_pairs_maps_canonical_fields(self) -> None:
        lines = [
            "Name: Kim Minsu",
            "Phone: 010-1234-5678",
            "Email: minsu@example.com",
            "Date: 2026-04-16",
            "Total: KRW 12,300",
        ]

        key_value_pairs, normalized_fields = extract_key_value_pairs(lines)

        self.assertEqual(key_value_pairs["Name"], "Kim Minsu")
        self.assertEqual(normalized_fields["name"], "Kim Minsu")
        self.assertEqual(normalized_fields["phone"], "010-1234-5678")
        self.assertEqual(normalized_fields["email"], "minsu@example.com")
        self.assertEqual(normalized_fields["date"], "2026-04-16")
        self.assertEqual(normalized_fields["amount"], "KRW 12,300")

    def test_canonicalize_korean_labels(self) -> None:
        self.assertEqual(canonicalize_label("\uc774\uba54\uc77c"), "email")
        self.assertEqual(canonicalize_label("\uc804\ud654\ubc88\ud638"), "phone")


if __name__ == "__main__":
    unittest.main()
