Write-Host "Re-triggering v1.3.1 release..." -ForegroundColor Yellow

Write-Host ""
Write-Host "Option 1: Re-run GitHub Actions (if you have GitHub CLI)" -ForegroundColor Cyan
try {
    $ghVersion = & gh --version 2>$null
    if ($LASTEXITCODE -eq 0) {
        Write-Host "   GitHub CLI detected" -ForegroundColor Green
        Write-Host "   Run this command to re-trigger workflow:" -ForegroundColor White
        Write-Host "   gh workflow run release.yml --repo ourstorycomic/SCEClient --ref v1.3.1" -ForegroundColor Gray
    } else {
        throw "GitHub CLI not found"
    }
} catch {
    Write-Host "   GitHub CLI not available" -ForegroundColor Yellow
}

Write-Host ""
Write-Host "Option 2: Manual workflow dispatch" -ForegroundColor Cyan
Write-Host "   1. Go to: https://github.com/ourstorycomic/SCEClient/actions/workflows/release.yml" -ForegroundColor White
Write-Host "   2. Click 'Run workflow'" -ForegroundColor White
Write-Host "   3. Enter version: 1.3.1" -ForegroundColor White
Write-Host "   4. Click 'Run workflow'" -ForegroundColor White

Write-Host ""
Write-Host "Option 3: Create manual release (fastest for testing)" -ForegroundColor Cyan
Write-Host "   .\create-manual-v131-release.ps1" -ForegroundColor Gray

Write-Host ""
Write-Host "Checking current Actions status..." -ForegroundColor Yellow
Write-Host "Go to: https://github.com/ourstorycomic/SCEClient/actions" -ForegroundColor Blue

Write-Host ""
Write-Host "After release is created, test with:" -ForegroundColor Green
Write-Host ".\test-public-update.ps1" -ForegroundColor Gray