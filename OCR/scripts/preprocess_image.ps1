param(
    [Parameter(Mandatory = $true)]
    [string]$InputPath,

    [Parameter(Mandatory = $true)]
    [string]$OutputPath,

    [Parameter(Mandatory = $true)]
    [ValidateSet("grayscale", "threshold", "resize2x", "threshold_resize2x")]
    [string]$Mode
)

# System.Drawing gives us a lightweight way to add image preprocessing on Windows
# without pulling a Python image library into the project.
Add-Type -AssemblyName System.Drawing

# Compile a tiny helper class once per script execution so PowerShell can call
# efficient .NET bitmap operations instead of re-implementing them in slow script loops.
Add-Type -ReferencedAssemblies System.Drawing @"
using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;

public static class ImagePreprocessor
{
    public static Bitmap Resize2X(Bitmap source)
    {
        Bitmap resized = new Bitmap(source.Width * 2, source.Height * 2, PixelFormat.Format24bppRgb);
        using (Graphics graphics = Graphics.FromImage(resized))
        {
            graphics.Clear(Color.White);
            graphics.InterpolationMode = InterpolationMode.HighQualityBicubic;
            graphics.PixelOffsetMode = PixelOffsetMode.HighQuality;
            graphics.CompositingQuality = CompositingQuality.HighQuality;
            graphics.DrawImage(source, 0, 0, resized.Width, resized.Height);
        }
        return resized;
    }

    public static Bitmap Grayscale(Bitmap source)
    {
        Bitmap grayscale = new Bitmap(source.Width, source.Height, PixelFormat.Format24bppRgb);
        using (Graphics graphics = Graphics.FromImage(grayscale))
        using (ImageAttributes attributes = new ImageAttributes())
        {
            ColorMatrix matrix = new ColorMatrix(new float[][]
            {
                new float[] {0.299f, 0.299f, 0.299f, 0, 0},
                new float[] {0.587f, 0.587f, 0.587f, 0, 0},
                new float[] {0.114f, 0.114f, 0.114f, 0, 0},
                new float[] {0, 0, 0, 1, 0},
                new float[] {0, 0, 0, 0, 1}
            });

            attributes.SetColorMatrix(matrix);
            graphics.DrawImage(
                source,
                new Rectangle(0, 0, source.Width, source.Height),
                0,
                0,
                source.Width,
                source.Height,
                GraphicsUnit.Pixel,
                attributes
            );
        }
        return grayscale;
    }

    public static Bitmap Threshold(Bitmap source, byte threshold)
    {
        Bitmap grayscale = Grayscale(source);
        Bitmap binary = new Bitmap(grayscale.Width, grayscale.Height, PixelFormat.Format24bppRgb);

        for (int y = 0; y < grayscale.Height; y++)
        {
            for (int x = 0; x < grayscale.Width; x++)
            {
                Color pixel = grayscale.GetPixel(x, y);
                int value = pixel.R >= threshold ? 255 : 0;
                Color output = Color.FromArgb(value, value, value);
                binary.SetPixel(x, y, output);
            }
        }

        grayscale.Dispose();
        return binary;
    }
}
"@

$resolvedInput = (Resolve-Path -LiteralPath $InputPath).Path
$inputBitmap = New-Object System.Drawing.Bitmap $resolvedInput
$processedBitmap = $null

try {
    # Each mode maps to a single, predictable preprocessing recipe so the behavior
    # is easy to reason about when you compare OCR results later.
    switch ($Mode) {
        "grayscale" {
            $processedBitmap = [ImagePreprocessor]::Grayscale($inputBitmap)
        }
        "threshold" {
            $processedBitmap = [ImagePreprocessor]::Threshold($inputBitmap, 160)
        }
        "resize2x" {
            $processedBitmap = [ImagePreprocessor]::Resize2X($inputBitmap)
        }
        "threshold_resize2x" {
            $binaryBitmap = [ImagePreprocessor]::Threshold($inputBitmap, 160)
            try {
                $processedBitmap = [ImagePreprocessor]::Resize2X($binaryBitmap)
            }
            finally {
                $binaryBitmap.Dispose()
            }
        }
    }

    if (-not $processedBitmap) {
        throw "No preprocessing result was produced for mode '$Mode'."
    }

    $outputDirectory = Split-Path -Parent $OutputPath
    if ($outputDirectory) {
        New-Item -ItemType Directory -Force -Path $outputDirectory | Out-Null
    }

    $processedBitmap.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    if ($processedBitmap) {
        $processedBitmap.Dispose()
    }
    $inputBitmap.Dispose()
}
