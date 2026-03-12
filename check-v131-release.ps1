Write-Host "Checking v1.3.1 release status..." -ForegroundColor Yellow

Write-Host ""
Write-Host "1. Checking all releases in public repo..." -ForegroundColor Cyan
try {
    $releases = Invoke-RestMethod -Uri "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases"
    
    Write-Host "   Found $($releases.Count) releases:" -ForegroundColor White
    foreach ($release in $releases) {
        $publishedDate = [DateTime]::Parse($release.published_at).ToString("yyyy-MM-dd HH:mm")
        Write-Host "   - $($release.tag_name) ($publishedDate)" -ForegroundColor Gray
    }
    
    $hasV131 = $releases | Where-Object { $_.tag_name -eq "v1.3.1" }
    if ($hasV131) {
        Write-Host "   ✅ v1.3.1 release found!" -ForegroundColor Green
    } else {
        Write-Host "   ❌ v1.3.1 release not found" -ForegroundColor Red
    }
    
} catch {
    Write-Host "   ❌ Cannot check releases: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host ""
Write-Host "2. Possible reasons why v1.3.1 is missing:" -ForegroundColor Cyan
Write-Host "   - GitHub Actions still running" -ForegroundColor White
Write-Host "   - GitHub Actions failed (token issue)" -ForegroundColor White
Write-Host "   - Token doesn't have correct permissions" -ForegroundColor White

Write-Host ""
Write-Host "3. Next steps:" -ForegroundColor Cyan
Write-Host "   A. Check Actions: https://github.com/ourstorycomic/SCEClient/actions" -ForegroundColor Blue
Write-Host "   B. If Actions failed, re-run the workflow" -ForegroundColor White
Write-Host "   C. If still failing, create manual release for testing" -ForegroundColor White

Write-Host ""
Write-Host "4. To re-run GitHub Actions:" -ForegroundColor Cyan
Write-Host "   - Go to Actions page" -ForegroundColor White
Write-Host "   - Find the v1.3.1 workflow run" -ForegroundColor White
Write-Host "   - Click 'Re-run jobs' if it failed" -ForegroundColor White

Write-Host ""
Write-Host "5. Manual release (if needed):" -ForegroundColor Cyan
Write-Host "   .\create-manual-v131-release.ps1" -ForegroundColor Gray