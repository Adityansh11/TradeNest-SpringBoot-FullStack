# TradeNest local API smoke test (Windows PowerShell 5.1+)
# Starts no services. Run scripts\start-all.ps1 first.
$ErrorActionPreference = 'Stop'
$base = @{
    auth      = 'http://localhost:8081'
    market    = 'http://localhost:8082'
    trading   = 'http://localhost:8083'
    analytics = 'http://localhost:8084'
}

function Invoke-Api($Method, $Uri, $Body = $null, $Token = $null) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    $params = @{ Method = $Method; Uri = $Uri; Headers = $headers; TimeoutSec = 12 }
    if ($null -ne $Body) {
        $params['ContentType'] = 'application/json'
        $params['Body'] = ($Body | ConvertTo-Json -Depth 10)
    }
    return Invoke-RestMethod @params
}

Write-Host "`nTradeNest API smoke test" -ForegroundColor Cyan
Write-Host 'Checking services...'
foreach ($entry in $base.GetEnumerator()) {
    try {
        $null = Invoke-Api GET "$($entry.Value)/actuator/health"
        Write-Host "  $($entry.Key): reachable" -ForegroundColor Green
    } catch {
        Write-Host "  $($entry.Key): not reachable at $($entry.Value)" -ForegroundColor Red
        Write-Host 'Start the services with scripts\start-all.ps1, then run this script again.' -ForegroundColor Yellow
        exit 1
    }
}

# Reuse a local test account if it already exists; otherwise create it once.
$username = 'tradenest_api_test'
$password = 'TradeNestTest123'
try {
    $auth = Invoke-Api POST "$($base.auth)/api/auth/login" @{ username = $username; password = $password }
} catch {
    try {
        $null = Invoke-Api POST "$($base.auth)/api/auth/register" @{ username = $username; password = $password; name = 'TradeNest API Test' }
        $auth = Invoke-Api POST "$($base.auth)/api/auth/login" @{ username = $username; password = $password }
    } catch {
        Write-Host "Could not create/login the local test account: $($_.Exception.Message)" -ForegroundColor Red
        exit 1
    }
}
$token = $auth.token
if ([string]::IsNullOrWhiteSpace($token)) {
    Write-Host 'Auth service did not return a JWT token.' -ForegroundColor Red
    exit 1
}
Write-Host "`nAuthenticated as $username (token kept inside this script)." -ForegroundColor Green

$tests = @(
    @{ Name = 'Auth profile';       Uri = "$($base.auth)/api/me";                 Token = $true },
    @{ Name = 'Market stocks';      Uri = "$($base.market)/api/stocks";           Token = $false },
    @{ Name = 'Trading portfolio';  Uri = "$($base.trading)/api/me/portfolio";    Token = $true },
    @{ Name = 'Trading orders';     Uri = "$($base.trading)/api/me/orders";       Token = $true },
    @{ Name = 'Analytics summary';  Uri = "$($base.analytics)/api/me/analytics";  Token = $true },
    @{ Name = 'Analytics insights'; Uri = "$($base.analytics)/api/me/insights";   Token = $true }
)

Write-Host "`nEndpoint results:" -ForegroundColor Cyan
foreach ($test in $tests) {
    try {
        $useToken = if ($test.Token) { $token } else { $null }
        $result = Invoke-Api GET $test.Uri $null $useToken
        $json = $result | ConvertTo-Json -Depth 5 -Compress
        if ($json.Length -gt 240) { $json = $json.Substring(0, 240) + '...' }
        Write-Host "  PASS  $($test.Name)" -ForegroundColor Green
        Write-Host "        $json" -ForegroundColor DarkGray
    } catch {
        $status = 'Request failed'
        if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
            $status = "HTTP $([int]$_.Exception.Response.StatusCode)"
        }
        Write-Host "  FAIL  $($test.Name) - $status" -ForegroundColor Red
        Write-Host "        $($_.Exception.Message)" -ForegroundColor DarkGray
    }
}

Write-Host "`nDone. This script tests the services directly; it does not disable API security." -ForegroundColor Cyan
