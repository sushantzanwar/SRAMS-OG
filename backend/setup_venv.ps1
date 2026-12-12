<#
.SYNOPSIS
Creates or updates a Python virtual environment for the SRAMS backend and
reconciles the OpenCV / Ultralytics namespace conflict so cv2.CascadeClassifier
and YOLOv8n (best.pt) both work reliably on Windows.
#>
param(
    [string]$VenvPath = (Join-Path $PSScriptRoot ".venv")
)

$ErrorActionPreference = "Stop"
$RequirementsPath = Join-Path $PSScriptRoot "requirements.txt"

if (-not (Test-Path $VenvPath)) {
    python -m venv $VenvPath
}

$PythonExe = Join-Path $VenvPath "Scripts\python.exe"
if (-not (Test-Path $PythonExe)) {
    throw "Virtual environment Python not found at $PythonExe"
}

& $PythonExe -m pip install --upgrade pip
& $PythonExe -m pip install -r $RequirementsPath
& $PythonExe -m pip uninstall -y opencv-python
& $PythonExe -m pip install --force-reinstall "opencv-python-headless>=4.10.0,<5.0.0"

Write-Host "Verifying cv2.CascadeClassifier and ultralytics..."
& $PythonExe -c "import cv2, ultralytics; assert hasattr(cv2, 'CascadeClassifier'); print('cv2:', cv2.__version__, 'CascadeClassifier: OK', 'ultralytics:', ultralytics.__version__)"
