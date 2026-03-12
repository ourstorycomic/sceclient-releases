param(
    [Parameter(Mandatory=$true)]
    [string]$Token
)

Write-Host "🔍 Testing GitHub API with token..." -ForegroundColor Yellow

$headers = @{
    "Authorization" = "token $Token"
    "Accept" = "application/vnd.github.v3+json"
    "User-Agent" = "SCEClient-Test"
}

try {
    $response = Invoke-RestMethod -Uri "https://api.github.com/repos/ourstorycomic/SCEClient/releases/latest" -Headers $headers
    
    Write-Host "✅ SUCCESS! Private repo access works!" -ForegroundColor Green
    Write-Host "   Version: $($response.tag_name)" -ForegroundColor White
    Write-Host "   Name: $($response.name)" -ForegroundColor White
    Write-Host "   Download: $($response.assets[0].browser_download_url)" -ForegroundColor Cyan
    
} catch {
    Write-Host "❌ FAILED: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "   Check token permissions" -ForegroundColor Yellow
}