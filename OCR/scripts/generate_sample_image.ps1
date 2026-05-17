param(
    [string]$OutputPath = ".\sample.png"
)

Add-Type -AssemblyName System.Drawing

$resolvedOutput = Resolve-Path -LiteralPath (Split-Path -Parent $OutputPath) -ErrorAction SilentlyContinue
if (-not $resolvedOutput) {
    $parent = Split-Path -Parent $OutputPath
    if ($parent) {
        New-Item -ItemType Directory -Force -Path $parent | Out-Null
    }
}

$bitmap = New-Object System.Drawing.Bitmap 1200, 420
$graphics = [System.Drawing.Graphics]::FromImage($bitmap)
$graphics.Clear([System.Drawing.Color]::White)
$graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

$font = New-Object System.Drawing.Font("Arial", 28, [System.Drawing.FontStyle]::Regular)
$brush = [System.Drawing.Brushes]::Black
$text = @"
Name: Kim Minsu
Phone: 010-1234-5678
Email: minsu@example.com
Date: 2026-04-16
Total: KRW 12,300
"@

$graphics.DrawString($text, $font, $brush, 40, 40)
$bitmap.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Png)

$graphics.Dispose()
$font.Dispose()
$bitmap.Dispose()

Write-Host "Created sample image at $OutputPath"

