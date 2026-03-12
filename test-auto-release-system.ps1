Write-Host "=== Testing Complete Auto-Release System ===" -ForegroundColor Yellow
Write-Host ""

# Test 1: Check if UpdateChecker points to public repo
Write-Host "1. Checking UpdateChecker configuration..." -ForegroundColor Cyan
$updateChecker = Get-Content "src/main/java/me/ethan/sceclient/updater/UpdateChecker.java"
$apiLine = $updateChecker | Select-String "GITHUB_API.*sceclient-releases"

if ($apiLine) {
    Write-Host "   ✅ UpdateChecker points to public repo" -ForegroundColor Green
} else {
    Write-Host "   ❌ UpdateChecker still points to private repo" -ForegroundColor Red
}

# Test 2: Check if public repo has releases
Write-Host ""
Write-Host "2. Testing public repository access..." -ForegroundColor Cyan
try {
    $response = Invoke-RestMethod -Uri "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases/latest"
    Write-Host "   ✅ Public repo accessible, latest: $($response.tag_name)" -ForegroundColor Green
} catch {
    Write-Host "   ❌ Cannot access public repo releases" -ForegroundColor Red
}

# Test 3: Check GitHub Actions workflow
Write-Host ""
Write-Host "3. Checking GitHub Actions workflow..." -ForegroundColor Cyan
$workflow = Get-Content ".github/workflows/release.yml"
$crossRepo = $workflow | Select-String "repository.*sceclient-releases"

if ($crossRepo) {
    Write-Host "   ✅ Workflow configured for cross-repo release" -ForegroundColor Green
} else {
    Write-Host "   ❌ Workflow not configured for cross-repo" -ForegroundColor Red
}

# Test 4: Check if auto-release script exists
Write-Host ""
Write-Host "4. Checking auto-release script..." -ForegroundColor Cyan
if (Test-Path "auto-release.bat") {
    Write-Host "   ✅ Auto-release script ready" -ForegroundColor Green
} else {
    Write-Host "   ❌ Auto-release script missing" -ForegroundColor Red
}

Write-Host ""
Write-Host "=== System Status ===" -ForegroundColor Yellow

$allGood = $apiLine -and $response -and $crossRepo -and (Test-Path "auto-release.bat")

if ($allGood) {
    Write-Host "🎉 AUTO-RELEASE SYSTEM READY!" -ForegroundColor Green
    Write-Host ""
    Write-Host "Next steps:" -ForegroundColor Cyan
    Write-Host "1. Setup GitHub token (see SETUP_AUTO_RELEASE.md)" -ForegroundColor White
    Write-Host "2. Test with: .\auto-release.bat 1.3.1" -ForegroundColor White
    Write-Host ""
    Write-Host "After setup, you can create releases with just one command!" -ForegroundColor Green
} else {
    Write-Host "⚠️  System needs configuration" -ForegroundColor Yellow
    Write-Host "Check the failed items above" -ForegroundColor White
}