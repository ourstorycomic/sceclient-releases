Write-Host "Checking GitHub Actions for v1.3.1 release..." -ForegroundColor Yellow

# Check if the workflow needs RELEASE_TOKEN
Write-Host ""
Write-Host "1. Checking if RELEASE_TOKEN is needed..." -ForegroundColor Cyan

$workflow = Get-Content ".github/workflows/release.yml"
$needsToken = $workflow | Select-String "RELEASE_TOKEN"

if ($needsToken) {
    Write-Host "   ⚠️  Workflow requires RELEASE_TOKEN secret" -ForegroundColor Yellow
    Write-Host "   You need to setup GitHub token first" -ForegroundColor White
    Write-Host ""
    Write-Host "Setup steps:" -ForegroundColor Cyan
    Write-Host "1. Create GitHub token with 'public_repo' scope" -ForegroundColor White
    Write-Host "2. Add to repo secrets as 'RELEASE_TOKEN'" -ForegroundColor White
    Write-Host "3. Go to: https://github.com/ourstorycomic/SCEClient/settings/secrets/actions" -ForegroundColor Gray
} else {
    Write-Host "   ✅ No special token required" -ForegroundColor Green
}

# Check current releases
Write-Host ""
Write-Host "2. Current releases in public repo..." -ForegroundColor Cyan
try {
    $releases = Invoke-RestMethod -Uri "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases"
    
    Write-Host "   Found $($releases.Count) releases:" -ForegroundColor White
    foreach ($release in $releases | Select-Object -First 3) {
        $publishedDate = [DateTime]::Parse($release.published_at).ToString("yyyy-MM-dd HH:mm")
        Write-Host "   - $($release.tag_name) ($publishedDate)" -ForegroundColor Gray
    }
    
    $latest = $releases[0]
    if ($latest.tag_name -eq "v1.3.1") {
        Write-Host "   ✅ v1.3.1 release found!" -ForegroundColor Green
    } else {
        Write-Host "   ⏳ v1.3.1 not ready yet, latest: $($latest.tag_name)" -ForegroundColor Yellow
    }
    
} catch {
    Write-Host "   ❌ Cannot check releases" -ForegroundColor Red
}

Write-Host ""
Write-Host "3. Next steps:" -ForegroundColor Cyan
if ($needsToken) {
    Write-Host "   → Setup RELEASE_TOKEN first (see SETUP_AUTO_RELEASE.md)" -ForegroundColor Yellow
    Write-Host "   → Then re-run the workflow or create new release" -ForegroundColor White
} else {
    Write-Host "   → Wait for GitHub Actions to complete" -ForegroundColor White
    Write-Host "   → Check: https://github.com/ourstorycomic/SCEClient/actions" -ForegroundColor Gray
}