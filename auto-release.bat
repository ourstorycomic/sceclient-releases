@echo off
setlocal enabledelayedexpansion

if "%1"=="" (
    echo Usage: auto-release.bat [version]
    echo Example: auto-release.bat 1.3.1
    exit /b 1
)

set VERSION=%1
echo 🚀 Tạo auto-release cho phiên bản %VERSION%...

echo.
echo 1. Cập nhật version trong build.gradle...
powershell -Command "(Get-Content build.gradle) -replace 'version = \".*\"', 'version = \"%VERSION%\"' | Set-Content build.gradle"

echo 2. Cập nhật version trong UpdateChecker.java...
powershell -Command "(Get-Content src/main/java/me/ethan/sceclient/updater/UpdateChecker.java) -replace 'CURRENT_VERSION = \".*\"', 'CURRENT_VERSION = \"%VERSION%\"' | Set-Content src/main/java/me/ethan/sceclient/updater/UpdateChecker.java"

echo 3. Commit changes...
git add .
git commit -m "Bump version to %VERSION%"

echo 4. Tạo tag...
git tag v%VERSION%

echo 5. Push changes và tag...
git push origin main
git push origin v%VERSION%

echo.
echo ✅ Auto-release đã được kích hoạt!
echo 📋 GitHub Actions sẽ tự động:
echo    - Build JAR file
echo    - Tạo release trong repo sceclient-releases
echo    - Upload JAR file
echo.
echo 🔗 Kiểm tra tại:
echo    - Actions: https://github.com/ourstorycomic/SCEClient/actions
echo    - Releases: https://github.com/ourstorycomic/sceclient-releases/releases
echo.
echo ⏳ Đợi vài phút để GitHub Actions hoàn thành...

pause