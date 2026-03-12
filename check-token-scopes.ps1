Write-Host "Checking GitHub token scopes..." -ForegroundColor Yellow

$token = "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"

$headers = @{
    "Authorization" = "token $token"
    "User-Agent" = "SCEClient-Updater"
}

try {
    # Make a request to get token info
    $response = Invoke-WebRequest -Uri "https://api.github.com/user" -Headers $headers
    
    Write-Host "Token is valid!" -ForegroundColor Green
    Write-Host "Rate limit remaining: $($response.Headers['X-RateLimit-Remaining'])" -ForegroundColor White
    
    # Check scopes
    if ($response.Headers['X-OAuth-Scopes']) {
        $scopes = $response.Headers['X-OAuth-Scopes'] -split ', '
        Write-Host "Token scopes:" -ForegroundColor Cyan
        foreach ($scope in $scopes) {
            Write-Host "  - $scope" -ForegroundColor White
        }
        
        # Check if we have repo access
        if ($scopes -contains "repo") {
            Write-Host "✅ Has 'repo' scope - should work with private repos" -ForegroundColor Green
        } elseif ($scopes -contains "public_repo") {
            Write-Host "⚠️  Only has 'public_repo' scope - won't work with private repos" -ForegroundColor Yellow
        } else {
            Write-Host "❌ No repository scopes found" -ForegroundColor Red
        }
    } else {
        Write-Host "No scope information available" -ForegroundColor Yellow
    }
    
} catch {
    Write-Host "Failed to check token: $($_.Exception.Message)" -ForegroundColor Red
}