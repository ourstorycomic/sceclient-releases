Write-Host "Checking why auto-release didn't work..." -ForegroundColor Yellow

Write-Host ""
Write-Host "1. Checking if tag v1.3.1 exists..." -ForegroundColor Cyan
try {
    $tags = git tag | Select-String "v1.3.1"
    if ($tags) {
        Write-Host "   ✅ Tag v1.3.1 exists locally" -ForegroundColor Green
    } else {
        Write-Host "   ❌ Tag v1.3.1 not found" -ForegroundColor Red
    }
} catch {
    Write-Host "   ❌ Cannot check tags" -ForegroundColor Red
}

Write-Host ""
Write-Host "2. Checking GitHub Actions workflow..." -ForegroundColor Cyan
$workflow = Get-Content ".github/workflows/release.yml"
$hasToken = $workflow | Select-String "RELEASE_TOKEN"

if ($hasToken) {
    Write-Host "   ⚠️  Workflow requires RELEASE_TOKEN secret" -ForegroundColor Yellow
    Write-Host "   This is why auto-release failed" -ForegroundColor White
} else {
    Write-Host "   ✅ No token required" -ForegroundColor Green
}

Write-Host ""
Write-Host "3. Current situation:" -ForegroundColor Cyan
Write-Host "   - ✅ Tag v1.3.1 created and pushed" -ForegroundColor Green
Write-Host "   - ⚠️  GitHub Actions triggered but needs RELEASE_TOKEN" -ForegroundColor Yellow
Write-Host "   - ❌ No release created in public repo yet" -ForegroundColor Red

Write-Host ""
Write-Host "4. Solutions:" -ForegroundColor Cyan
Write-Host "   Option A: Setup RELEASE_TOKEN (recommended)" -ForegroundColor White
Write-Host "     1. Create GitHub token with 'public_repo' scope" -ForegroundColor Gray
Write-Host "     2. Add to repo secrets: https://github.com/ourstorycomic/SCEClient/settings/secrets/actions" -ForegroundColor Gray
Write-Host "     3. Name: RELEASE_TOKEN" -ForegroundColor Gray
Write-Host "     4. Re-run failed workflow or create new release" -ForegroundColor Gray
Write-Host ""
Write-Host "   Option B: Manual release (quick test)" -ForegroundColor White
Write-Host "     1. Go to: https://github.com/ourstorycomic/sceclient-releases/releases/new" -ForegroundColor Gray
Write-Host "     2. Tag: v1.3.1, Upload: build/libs/S.C.E Client-1.3.1.jar" -ForegroundColor Gray

Write-Host ""
Write-Host "5. Check Actions status:" -ForegroundColor Cyan
Write-Host "   https://github.com/ourstorycomic/SCEClient/actions" -ForegroundColor Blue