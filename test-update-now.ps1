Write-Host "Testing auto-update with GitHub token..." -ForegroundColor Yellow

$repo = "ourstorycomic/SCEClient"
$apiUrl = "https://api.github.com/repos/$repo/releases/latest"
$token = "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"

Write-Host "Repository: $repo" -ForegroundColor Cyan
Write-Host "API URL: $apiUrl" -ForegroundColor Cyan

try {
    $headers = @{
        "Authorization" = "token $token"
        "Accept" = "application/vnd.github.v3+json"
        "User-Agent" = "SCEClient-Updater"
    }
    
    Write-Host "Making API request with token..." -ForegroundColor White
    $response = Invoke-RestMethod -Uri $apiUrl -Headers $headers
    
    Write-Host "SUCCESS! Release found:" -ForegroundColor Green
    Write-Host "Version: $($response.tag_name)" -ForegroundColor White
    Write-Host "Name: $($response.name)" -ForegroundColor White
    Write-Host "Published: $($response.published_at)" -ForegroundColor White
    
    if ($response.assets -and $response.assets.Count -gt 0) {
        Write-Host "Assets found:" -ForegroundColor Green
        foreach ($asset in $response.assets) {
            $assetInfo = "- " + $asset.name + " (" + $asset.size + " bytes)"
            Write-Host "  $assetInfo" -ForegroundColor White
            Write-Host "    Download: $($asset.browser_download_url)" -ForegroundColor Gray
        }
    } else {
        Write-Host "No assets found in release" -ForegroundColor Yellow
    }
    
} catch {
    Write-Host "FAILED: $($_.Exception.Message)" -ForegroundColor Red
    
    if ($_.Exception.Response) {
        $statusCode = $_.Exception.Response.StatusCode.value__
        Write-Host "Status Code: $statusCode" -ForegroundColor Red
        
        if ($statusCode -eq 404) {
            Write-Host "Possible causes:" -ForegroundColor Yellow
            Write-Host "  1. No releases exist yet" -ForegroundColor White
            Write-Host "  2. Token does not have access to private repo" -ForegroundColor White
            Write-Host "  3. Repository name is incorrect" -ForegroundColor White
        }
    }
}

Write-Host ""
Write-Host "Checking repository info..." -ForegroundColor Yellow
try {
    $repoUrl = "https://api.github.com/repos/$repo"
    $repoInfo = Invoke-RestMethod -Uri $repoUrl -Headers $headers
    Write-Host "Repository accessible:" -ForegroundColor Green
    Write-Host "  Name: $($repoInfo.full_name)" -ForegroundColor White
    Write-Host "  Private: $($repoInfo.private)" -ForegroundColor White
    Write-Host "  Default branch: $($repoInfo.default_branch)" -ForegroundColor White
} catch {
    Write-Host "Cannot access repository info" -ForegroundColor Red
}