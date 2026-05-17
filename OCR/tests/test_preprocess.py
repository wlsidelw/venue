import unittest

from ocr_app.preprocess import DEFAULT_PREPROCESSING_MODE, PREPROCESSING_MODES, normalize_preprocessing_mode


class PreprocessTests(unittest.TestCase):
    def test_normalize_preprocessing_mode_accepts_known_mode(self) -> None:
        self.assertEqual(normalize_preprocessing_mode("threshold"), "threshold")

    def test_normalize_preprocessing_mode_defaults_to_none(self) -> None:
        self.assertEqual(normalize_preprocessing_mode(None), DEFAULT_PREPROCESSING_MODE)

    def test_normalize_preprocessing_mode_rejects_unknown_mode(self) -> None:
        with self.assertRaises(ValueError):
            normalize_preprocessing_mode("unknown-mode")

    def test_supported_modes_include_resize_pipeline(self) -> None:
        self.assertIn("threshold_resize2x", PREPROCESSING_MODES)


if __name__ == "__main__":
    unittest.main()
