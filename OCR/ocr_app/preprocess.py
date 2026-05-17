from __future__ import annotations

import shutil
import subprocess
import tempfile
from contextlib import AbstractContextManager
from pathlib import Path


# These are the preprocessing modes surfaced to both the CLI and the upload UI.
# Keeping the definitions in one module prevents the available options from drifting.
DEFAULT_PREPROCESSING_MODE = "none"
PREPROCESSING_MODES: dict[str, str] = {
    "none": "Use the uploaded image as-is.",
    "grayscale": "Convert the image to grayscale before OCR.",
    "threshold": "Turn the image into high-contrast black and white.",
    "resize2x": "Upscale the image to make small text easier to read.",
    "threshold_resize2x": "Threshold first, then upscale the result.",
}


def normalize_preprocessing_mode(raw_mode: str | None) -> str:
    """Validate external input so every caller ends up with a known mode value."""
    mode = (raw_mode or DEFAULT_PREPROCESSING_MODE).strip().lower()
    if mode not in PREPROCESSING_MODES:
        choices = ", ".join(PREPROCESSING_MODES)
        raise ValueError(f"Unsupported preprocessing mode '{mode}'. Choose one of: {choices}")
    return mode


class PreparedImage(AbstractContextManager[Path]):
    """
    Wrap optional preprocessing in a context manager so the OCR service can always
    use `with ... as image_path:` regardless of whether a temporary file was created.
    """

    def __init__(self, source_image: Path, *, mode: str) -> None:
        self.source_image = source_image
        self.mode = normalize_preprocessing_mode(mode)
        self.prepared_path: Path | None = None

    def __enter__(self) -> Path:
        if self.mode == DEFAULT_PREPROCESSING_MODE:
            self.prepared_path = self.source_image
            return self.source_image

        output_handle = tempfile.NamedTemporaryFile(delete=False, suffix=".png")
        output_handle.close()

        output_path = Path(output_handle.name)
        run_preprocessing(self.source_image, output_path, mode=self.mode)
        self.prepared_path = output_path
        return output_path

    def __exit__(self, exc_type, exc, tb) -> None:
        if self.prepared_path and self.prepared_path != self.source_image:
            self.prepared_path.unlink(missing_ok=True)


def run_preprocessing(input_path: Path, output_path: Path, *, mode: str) -> None:
    """Delegate image manipulation to a PowerShell script backed by System.Drawing."""
    normalized_mode = normalize_preprocessing_mode(mode)
    if normalized_mode == DEFAULT_PREPROCESSING_MODE:
        raise ValueError("run_preprocessing() should not be called for 'none' mode.")

    powershell = shutil.which("powershell") or shutil.which("pwsh")
    if powershell is None:
        raise RuntimeError("PowerShell is required to run image preprocessing on this project.")

    script_path = Path(__file__).resolve().parent.parent / "scripts" / "preprocess_image.ps1"
    if not script_path.exists():
        raise FileNotFoundError(f"Preprocessing script was not found: {script_path}")

    completed = subprocess.run(
        [
            powershell,
            "-NoProfile",
            "-ExecutionPolicy",
            "Bypass",
            "-File",
            str(script_path),
            "-InputPath",
            str(input_path),
            "-OutputPath",
            str(output_path),
            "-Mode",
            normalized_mode,
        ],
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )

    if completed.returncode != 0:
        stderr = completed.stderr.strip()
        raise RuntimeError(stderr or "Image preprocessing failed.")
