# Local run on Windows (PowerShell). Needs JDK 21+ and Maven. Uses embedded H2 files under .\data
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
mvn -q -DskipTests package
New-Item -ItemType Directory -Force logs, data | Out-Null
if (-not $env:JWT_SECRET)    { $env:JWT_SECRET = "dev-only-secret-change-me-before-deploying-0123456789" }
if (-not $env:INTERNAL_KEY)  { $env:INTERNAL_KEY = "dev-internal-key-change-me" }

function Start-Svc($name) {
    $p = Start-Process java -ArgumentList "-jar", "$name/target/$name-2.0.0.jar" -PassThru -WindowStyle Hidden `
        -RedirectStandardOutput "logs/$name.log" -RedirectStandardError "logs/$name.err.log"
    $p.Id | Out-File "logs/$name.pid"
    Write-Host "started $name (pid $($p.Id))"
}
Start-Svc market-service
Start-Svc auth-service
Start-Sleep 6
Start-Svc trading-service
Start-Svc analytics-service
Start-Sleep 4
Start-Svc api-gateway
Write-Host "`nOpen http://localhost:8080  (auth 8081, market 8082, trading 8083, analytics 8084)"
Write-Host "Stop with scripts\stop-all.ps1"
