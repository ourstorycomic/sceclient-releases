Write-Host "=== Testing Both Auto-Update Approaches ===" -ForegroundColor Yellow
Write-Host ""

# Test 1: Current approach with token (needs repo scope)
Write-Host "1. Testing PRIVATE repo with token (current approach):" -ForegroundColor Cyan
Write-Host "   Repository: ourstorycomic/SCEClient (private)" -ForegroundColor White

$privateRepo = "ourstorycomic/SCEClient"
$token = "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"

$headers = @{
    "Authorization" = "token $token"
    "Accept" = "application/vnd.github.v3+json"
    "User-Agent" = "SCEClient-Updater"
}

try {
    $response = Invoke-RestMethod -Uri "https://api.github.com/repos/$privateRepo/releases/latest" -Headers $headers
    Write-Host "   ✅ SUCCESS: Found release $($response.tag_name)" -ForegroundColor Green
} catch {
    Write-Host "   ❌ FAILED: Token needs 'repo' scope for private repos" -ForegroundColor Red
    Write-Host "   Current scope: public_repo (insufficient)" -ForegroundColor Yellow
}

Write-Host ""

# Test 2: Public releases repo approach (no token needed)
Write-Host "2. Testing PUBLIC releases repo (recommended approach):" -ForegroundColor Cyan
Write-Host "   Repository: ourstorycomic/sceclient-releases (public)" -ForegroundColor White

$publicRepo = "ourstorycomic/sceclient-releases"

try {
    # No token needed for public repo
    $response = Invoke-RestMethod -Uri "https://api.github.com/repos/$publicRepo/releases/latest"
    Write-Host "   ✅ SUCCESS: Found release $($response.tag_name)" -ForegroundColor Green
} catch {
    if ($_.Exception.Response.StatusCode.value__ -eq 404) {
        Write-Host "   ⚠️  Repository exists but no releases yet" -ForegroundColor Yellow
        Write-Host "   Need to create first release in public repo" -ForegroundColor White
    } else {
        Write-Host "   ❌ FAILED: $($_.Exception.Message)" -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "=== Recommendations ===" -ForegroundColor Yellow
Write-Host "Option 1: Generate new token with 'repo' scope" -ForegroundColor White
Write-Host "  ✅ Quick fix" -ForegroundColor Green
Write-Host "  ❌ Token has high privileges" -ForegroundColor Red
Write-Host ""
Write-Host "Option 2: Use separate public releases repository" -ForegroundColor White  
Write-Host "  ✅ More secure (source code stays private)" -ForegroundColor Green
Write-Host "  ✅ No high-privilege token needed" -ForegroundColor Green
Write-Host "  ❌ Slightly more complex setup" -ForegroundColor Yellow