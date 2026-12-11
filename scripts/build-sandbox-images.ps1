# Builds the sandbox images the execution worker runs candidate code in (Windows PowerShell).
#   .\scripts\build-sandbox-images.ps1
$ErrorActionPreference = "Stop"
Push-Location (Join-Path $PSScriptRoot "..\sandbox")
try {
    docker build -f java/Dockerfile -t interviewprep/sandbox-java:21 .
    if ($LASTEXITCODE -ne 0) { throw "java image build failed" }
    docker build -f python/Dockerfile -t interviewprep/sandbox-python:3.12 .
    if ($LASTEXITCODE -ne 0) { throw "python image build failed" }
    docker images --format "{{.Repository}}:{{.Tag}}  {{.Size}}" | Select-String "interviewprep/sandbox"
}
finally {
    Pop-Location
}
