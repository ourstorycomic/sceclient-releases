Write-Host "Testing GitHub API..." -ForegroundColor Yellow

$repo = "ourstorycomic/SCEClient"
$apiUrl = "https://api.github.com/repos/$repo/releases/latest"

Write-Host "API URL: $apiUrl" -ForegroundColor Cyan

try {
    $response = Invoke-RestMethod -Uri $apiUrl
    Write-Host "SUCCESS! Latest release:" -ForegroundColor Green
    Write-Host "Version: $($response.tag_name)" -ForegroundColor White
    Write-Host "Name: $($response.name)" -ForegroundColor White
} catch {
    Write-Host "FAILED: No releases found" -ForegroundColor Red
    Write-Host "Check: https://github.com/$repo/releases" -ForegroundColor Yellow
    Write-Host "Actions: https://github.com/$repo/actions" -ForegroundColor Yellow
}