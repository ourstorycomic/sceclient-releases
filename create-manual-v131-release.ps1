Write-Host "Creating manual v1.3.1 release for testing..." -ForegroundColor Yellow

# Check if JAR exists
$jarFile = "build/libs/S.C.E Client-1.3.1.jar"
if (-not (Test-Path $jarFile)) {
    Write-Host "JAR file not found: $jarFile" -ForegroundColor Red
    Write-Host "Run: .\gradlew.bat clean jar --no-daemon" -ForegroundColor White
    exit 1
}

$jarSize = (Get-Item $jarFile).Length / 1MB
Write-Host "JAR file ready: $jarFile ($([math]::Round($jarSize, 2)) MB)" -ForegroundColor Green

Write-Host ""
Write-Host "Manual steps to create v1.3.1 release:" -ForegroundColor Cyan
Write-Host ""
Write-Host "1. Go to: https://github.com/ourstorycomic/sceclient-releases/releases/new" -ForegroundColor White
Write-Host ""
Write-Host "2. Fill in release info:" -ForegroundColor White
Write-Host "   Tag version: v1.3.1" -ForegroundColor Gray
Write-Host "   Release title: SCE Client 1.3.1" -ForegroundColor Gray
Write-Host ""
Write-Host "3. Upload JAR file:" -ForegroundColor White
Write-Host "   File: $((Get-Item $jarFile).FullName)" -ForegroundColor Gray
Write-Host ""
Write-Host "4. Click Publish release" -ForegroundColor White
Write-Host ""
Write-Host "5. Test auto-update:" -ForegroundColor White
Write-Host "   .\test-public-update.ps1" -ForegroundColor Gray

Write-Host ""
Write-Host "Expected result:" -ForegroundColor Yellow
Write-Host "   - Client v1.3.0 should detect v1.3.1 update" -ForegroundColor White
Write-Host "   - Update notification should appear" -ForegroundColor White
Write-Host "   - New Test button should be visible after update" -ForegroundColor White