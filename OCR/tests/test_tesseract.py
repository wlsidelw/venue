import unittest

from ocr_app.tesseract import average_confidence, parse_tsv_output


class TesseractParsingTests(unittest.TestCase):
    def test_parse_tsv_output_reads_word_rows(self) -> None:
        sample_tsv = "\n".join(
            [
                "level\tpage_num\tblock_num\tpar_num\tline_num\tword_num\tleft\ttop\twidth\theight\tconf\ttext",
                "1\t1\t0\t0\t0\t0\t0\t0\t1200\t420\t-1\t",
                "5\t1\t1\t1\t1\t1\t40\t40\t90\t24\t96.2\tName",
                "5\t1\t1\t1\t1\t2\t150\t40\t120\t24\t91.0\tKim",
            ]
        )

        words = parse_tsv_output(sample_tsv)

        self.assertEqual(len(words), 2)
        self.assertEqual(words[0].text, "Name")
        self.assertAlmostEqual(words[1].confidence, 91.0)
        self.assertAlmostEqual(average_confidence(words), 93.6)


if __name__ == "__main__":
    unittest.main()
