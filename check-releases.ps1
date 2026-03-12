Write-Host "Checking all releases..." -ForegroundColor Yellow

$repo = "ourstorycomic/SCEClient"
$token = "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"

$headers = @{
    "Authorization" = "token $token"
    "Accept" = "application/vnd.github.v3+json"
    "User-Agent" = "SCEClient-Updater"
}

# Check all releases
Write-Host "1. Checking all releases..." -ForegroundColor Cyan
try {
    $allReleasesUrl = "https://api.github.com/repos/$repo/releases"
    $releases = Invoke-RestMethod -Uri $allReleasesUrl -Headers $headers
    
    if ($releases.Count -gt 0) {
        Write-Host "Found $($releases.Count) releases:" -ForegroundColor Green
        foreach ($release in $releases) {
            Write-Host "  - $($release.tag_name): $($release.name)" -ForegroundColor White
        }
    } else {
        Write-Host "No releases found" -ForegroundColor Yellow
    }
} catch {
    Write-Host "Failed to get releases: $($_.Exception.Message)" -ForegroundColor Red
}

# Check repository access
Write-Host ""
Write-Host "2. Checking repository access..." -ForegroundColor Cyan
try {
    $repoUrl = "https://api.github.com/repos/$repo"
    $repoInfo = Invoke-RestMethod -Uri $repoUrl -Headers $headers
    Write-Host "Repository accessible:" -ForegroundColor Green
    Write-Host "  Name: $($repoInfo.full_name)" -ForegroundColor White
    Write-Host "  Private: $($repoInfo.private)" -ForegroundColor White
} catch {
    Write-Host "Cannot access repository: $($_.Exception.Message)" -ForegroundColor Red
}

# Check user info
Write-Host ""
Write-Host "3. Checking token user..." -ForegroundColor Cyan
try {
    $userUrl = "https://api.github.com/user"
    $userInfo = Invoke-RestMethod -Uri $userUrl -Headers $headers
    Write-Host "Token belongs to: $($userInfo.login)" -ForegroundColor Green
} catch {
    Write-Host "Cannot get user info: $($_.Exception.Message)" -ForegroundColor Red
}