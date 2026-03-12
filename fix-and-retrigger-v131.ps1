Write-Host "Fixing and re-triggering v1.3.1 release..." -ForegroundColor Yellow

Write-Host ""
Write-Host "1. Build.gradle has been fixed (minecraft version = 1.8.9)" -ForegroundColor Green

Write-Host ""
Write-Host "2. Re-triggering GitHub Actions for v1.3.1..." -ForegroundColor Cyan

Write-Host "   Option A: Manual workflow dispatch (recommended)" -ForegroundColor White
Write-Host "   1. Go to: https://github.com/ourstorycomic/SCEClient/actions/workflows/release.yml" -ForegroundColor Gray
Write-Host "   2. Click 'Run workflow'" -ForegroundColor Gray
Write-Host "   3. Branch: main" -ForegroundColor Gray
Write-Host "   4. Version: 1.3.1" -ForegroundColor Gray
Write-Host "   5. Click 'Run workflow'" -ForegroundColor Gray

Write-Host ""
Write-Host "   Option B: Re-run existing failed workflow" -ForegroundColor White
Write-Host "   1. Go to: https://github.com/ourstorycomic/SCEClient/actions" -ForegroundColor Gray
Write-Host "   2. Find the failed v1.3.1 workflow" -ForegroundColor Gray
Write-Host "   3. Click 'Re-run jobs'" -ForegroundColor Gray

Write-Host ""
Write-Host "3. Expected result:" -ForegroundColor Cyan
Write-Host "   - GitHub Actions should build successfully" -ForegroundColor White
Write-Host "   - Release v1.3.1 will be created in public repo" -ForegroundColor White
Write-Host "   - JAR file will be uploaded automatically" -ForegroundColor White

Write-Host ""
Write-Host "4. Monitor progress:" -ForegroundColor Cyan
Write-Host "   Actions: https://github.com/ourstorycomic/SCEClient/actions" -ForegroundColor Blue
Write-Host "   Releases: https://github.com/ourstorycomic/sceclient-releases/releases" -ForegroundColor Blue

Write-Host ""
Write-Host "5. Test after completion:" -ForegroundColor Green
Write-Host "   .\test-public-update.ps1" -ForegroundColor Gray

Write-Host ""
Write-Host "Note: The build should work now because minecraft version is fixed to 1.8.9" -ForegroundColor Yellow