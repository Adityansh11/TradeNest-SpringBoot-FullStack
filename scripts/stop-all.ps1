Set-Location (Join-Path $PSScriptRoot "..")
Get-ChildItem logs\*.pid -ErrorAction SilentlyContinue | ForEach-Object {
    Stop-Process -Id (Get-Content $_) -Force -ErrorAction SilentlyContinue
    Write-Host "stopped $($_.BaseName)"
    Remove-Item $_
}
