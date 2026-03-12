param(
    [Parameter(Mandatory=$true)]
    [string]$Version
)

Write-Host "Creating public release v$Version..." -ForegroundColor Yellow

# Build the JAR first
Write-Host "1. Building JAR file..." -ForegroundColor Cyan
try {
    $buildResult = & .\gradlew.bat clean jar --no-daemon 2>&1
    if ($LASTEXITCODE -eq 0) {
        Write-Host "   ✅ Build successful" -ForegroundColor Green
    } else {
        Write-Host "   ❌ Build failed" -ForegroundColor Red
        Write-Host $buildResult
        exit 1
    }
} catch {
    Write-Host "   ❌ Build error: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}

# Find the built JAR
$jarFile = Get-ChildItem "build/libs/*.jar" | Select-Object -First 1
if (-not $jarFile) {
    Write-Host "❌ No JAR file found in build/libs/" -ForegroundColor Red
    exit 1
}

Write-Host "   JAR file: $($jarFile.Name)" -ForegroundColor White

# Create release using GitHub CLI (if available) or manual instructions
Write-Host ""
Write-Host "2. Creating GitHub release..." -ForegroundColor Cyan

# Check if GitHub CLI is available
try {
    $ghVersion = & gh --version 2>$null
    if ($LASTEXITCODE -eq 0) {
        Write-Host "   Using GitHub CLI..." -ForegroundColor White
        
        # Create release in public repo
        $releaseCmd = "gh release create v$Version '$($jarFile.FullName)' --repo ourstorycomic/sceclient-releases --title 'SCE Client $Version' --notes 'Auto-generated release for SCE Client $Version'"
        
        Write-Host "   Command: $releaseCmd" -ForegroundColor Gray
        Write-Host ""
        Write-Host "   Please run this command manually:" -ForegroundColor Yellow
        Write-Host "   $releaseCmd" -ForegroundColor White
        
    } else {
        throw "GitHub CLI not found"
    }
} catch {
    Write-Host "   GitHub CLI not available, manual steps:" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "   Manual steps to create release:" -ForegroundColor Cyan
    Write-Host "   1. Go to: https://github.com/ourstorycomic/sceclient-releases/releases/new" -ForegroundColor White
    Write-Host "   2. Tag: v$Version" -ForegroundColor White
    Write-Host "   3. Title: SCE Client $Version" -ForegroundColor White
    Write-Host "   4. Upload JAR: $($jarFile.FullName)" -ForegroundColor White
    Write-Host "   5. Click 'Publish release'" -ForegroundColor White
}

Write-Host ""
Write-Host "3. Testing auto-update after release..." -ForegroundColor Cyan
Write-Host "   After creating the release, run: .\test-public-update.ps1" -ForegroundColor White