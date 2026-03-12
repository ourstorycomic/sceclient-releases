@echo off
REM Script để tạo release mới trên Windows
REM Sử dụng: release.bat 1.2.1

if "%1"=="" (
    echo Cách sử dụng: release.bat ^<version^>
    echo Ví dụ: release.bat 1.2.1
    exit /b 1
)

set VERSION=%1
set TAG=v%VERSION%

echo 🚀 Tạo release phiên bản %VERSION%...

REM Kiểm tra git status (đơn giản hóa)
for /f %%i in ('git status --porcelain 2^>nul ^| find /c /v ""') do set CHANGES=%%i
if %CHANGES% gtr 0 (
    echo ❌ Có thay đổi chưa commit. Vui lòng commit trước khi release.
    git status
    exit /b 1
)

REM Cập nhật version trong build.gradle
echo 📝 Cập nhật version trong build.gradle...
powershell -Command "(gc build.gradle) -replace 'version = \".*\"', 'version = \"%VERSION%\"' | Out-File -encoding UTF8 build.gradle"

REM Commit thay đổi version
git add build.gradle
git commit -m "Bump version to %VERSION%"

REM Tạo và push tag
echo 🏷️  Tạo tag %TAG%...
git tag -a "%TAG%" -m "Release version %VERSION%"

echo 📤 Push changes và tag...
git push origin main
git push origin "%TAG%"

echo ✅ Release %VERSION% đã được tạo!
echo 🔗 Kiểm tra tại: https://github.com/ourstorycomic/sceclient-releases/releases
echo ⏳ GitHub Actions sẽ tự động build và upload file JAR...
pause