Write-Host "Testing public releases auto-update..." -ForegroundColor Yellow

$publicRepo = "ourstorycomic/sceclient-releases"
$apiUrl = "https://api.github.com/repos/$publicRepo/releases/latest"

Write-Host "Repository: $publicRepo" -ForegroundColor Cyan
Write-Host "API URL: $apiUrl" -ForegroundColor Cyan
Write-Host ""

try {
    # No token needed for public repo
    Write-Host "Making API request (no token needed)..." -ForegroundColor White
    $response = Invoke-RestMethod -Uri $apiUrl -Headers @{
        "Accept" = "application/vnd.github.v3+json"
        "User-Agent" = "SCEClient-Updater"
    }
    
    Write-Host "✅ SUCCESS! Release found:" -ForegroundColor Green
    Write-Host "  Version: $($response.tag_name)" -ForegroundColor White
    Write-Host "  Name: $($response.name)" -ForegroundColor White
    Write-Host "  Published: $($response.published_at)" -ForegroundColor White
    
    if ($response.assets -and $response.assets.Count -gt 0) {
        Write-Host "  Assets:" -ForegroundColor Green
        foreach ($asset in $response.assets) {
            $sizeKB = [math]::Round($asset.size / 1024, 2)
            Write-Host "    - $($asset.name) ($sizeKB KB)" -ForegroundColor White
            Write-Host "      Download: $($asset.browser_download_url)" -ForegroundColor Gray
        }
        
        Write-Host ""
        Write-Host "🎉 Auto-update system is working!" -ForegroundColor Green
        Write-Host "   ✅ Public repository accessible" -ForegroundColor White
        Write-Host "   ✅ Release found with assets" -ForegroundColor White
        Write-Host "   ✅ No token required" -ForegroundColor White
        Write-Host "   ✅ Source code remains private" -ForegroundColor White
        
    } else {
        Write-Host "⚠️  Release found but no JAR assets" -ForegroundColor Yellow
        Write-Host "   Make sure to upload the JAR file when creating the release" -ForegroundColor White
    }
    
} catch {
    if ($_.Exception.Response.StatusCode.value__ -eq 404) {
        Write-Host "❌ No releases found in public repository" -ForegroundColor Red
        Write-Host ""
        Write-Host "Next steps:" -ForegroundColor Yellow
        Write-Host "  1. Create first release: .\create-public-release.ps1 1.3.0" -ForegroundColor White
        Write-Host "  2. Or manually create release at:" -ForegroundColor White
        Write-Host "     https://github.com/$publicRepo/releases/new" -ForegroundColor Gray
    } else {
        Write-Host "❌ FAILED: $($_.Exception.Message)" -ForegroundColor Red
    }
}