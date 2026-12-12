<#
.SYNOPSIS
Creates or updates a Python virtual environment for the SRAMS backend and
verifies OpenCV 4.x (cv2.CascadeClassifier) and Ultralytics compatibility.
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
& $PythonExe -m pip check

Write-Host "Verifying cv2.CascadeClassifier and ultralytics..."
& $PythonExe -c "import cv2, ultralytics; assert hasattr(cv2, 'CascadeClassifier'); print('cv2:', cv2.__version__, 'CascadeClassifier: OK', 'ultralytics:', ultralytics.__version__)"
