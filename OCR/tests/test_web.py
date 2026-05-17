import unittest

from ocr_app.web import choose_suffix, parse_form_payload, sanitize_filename


class WebTests(unittest.TestCase):
    def test_parse_form_payload_extracts_fields_and_file(self) -> None:
        boundary = "----CodexBoundary"
        body = (
            f"--{boundary}\r\n"
            'Content-Disposition: form-data; name="lang"\r\n\r\n'
            "kor+eng\r\n"
            f"--{boundary}\r\n"
            'Content-Disposition: form-data; name="preprocess"\r\n\r\n'
            "threshold\r\n"
            f"--{boundary}\r\n"
            'Content-Disposition: form-data; name="include_words"\r\n\r\n'
            "on\r\n"
            f"--{boundary}\r\n"
            'Content-Disposition: form-data; name="image"; filename="scan.png"\r\n'
            "Content-Type: image/png\r\n\r\n"
        ).encode("utf-8") + b"PNGDATA" + f"\r\n--{boundary}--\r\n".encode("utf-8")

        fields, uploaded_file = parse_form_payload(
            f"multipart/form-data; boundary={boundary}",
            body,
        )

        self.assertEqual(fields["lang"], "kor+eng")
        self.assertEqual(fields["preprocess"], "threshold")
        self.assertEqual(fields["include_words"], "on")
        self.assertIsNotNone(uploaded_file)
        assert uploaded_file is not None
        self.assertEqual(uploaded_file.filename, "scan.png")
        self.assertEqual(uploaded_file.payload, b"PNGDATA")

    def test_sanitize_filename_removes_paths(self) -> None:
        self.assertEqual(sanitize_filename(r"..\folder\scan 01.png"), "scan_01.png")

    def test_choose_suffix_prefers_supported_extensions(self) -> None:
        self.assertEqual(choose_suffix("scan.jpeg", "image/png"), ".jpeg")
        self.assertEqual(choose_suffix("scan.unknown", "image/png"), ".png")


if __name__ == "__main__":
    unittest.main()
