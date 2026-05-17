# OCR JSON Extractor

This project provides a small OCR feature that:

- reads an image file with Tesseract
- extracts the recognized text
- normalizes the text
- detects useful entities such as email, phone, date, amount, URL, and business number
- returns structured JSON for downstream processing
- exposes a local upload page for analyzing already scanned image files

## Requirements

- Windows, macOS, or Linux
- Python 3.11+
- Tesseract installed and available on `PATH`

This workspace already has Tesseract installed in the current environment.

## Run

Use the package directly with the Python launcher:

```powershell
py -m ocr_app .\path\to\image.png
```

Useful options:

```powershell
py -m ocr_app .\sample.png --lang kor+eng --include-words
py -m ocr_app .\sample.png --output .\result.json
py -m ocr_app .\sample.png --compact
py -m ocr_app .\sample.png --preprocess threshold
```

## Run the Upload UI

If you want users to upload image files that were already scanned and saved on a computer, start the local web server:

```powershell
py -m ocr_app.web --host 127.0.0.1 --port 8000
```

Then open `http://127.0.0.1:8000` in a browser and upload a saved image file.

Available preprocessing modes:

- `none`
- `grayscale`
- `threshold`
- `resize2x`
- `threshold_resize2x`

## Output Shape

The command prints JSON like this:

```json
{
  "source_image": "D:/codex_workspace/OCR/sample.png",
  "language": "kor+eng",
  "tesseract": {
    "psm": 6,
    "oem": 3
  },
  "summary": {
    "line_count": 5,
    "word_count": 12,
    "average_confidence": 93.4
  },
  "text": {
    "raw": "Name: Kim Minsu",
    "normalized": "Name: Kim Minsu",
    "lines": ["Name: Kim Minsu"]
  },
  "entities": {
    "emails": [],
    "phones": [],
    "urls": [],
    "dates": [],
    "amounts": [],
    "business_numbers": []
  },
  "key_value_pairs": {
    "Name": "Kim Minsu"
  },
  "normalized_fields": {
    "name": "Kim Minsu"
  }
}
```

## Create a Sample Image

You can generate a local test image with:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\generate_sample_image.ps1 -OutputPath .\sample.png
```

## Test

```powershell
py -m unittest discover -s tests -v
```
