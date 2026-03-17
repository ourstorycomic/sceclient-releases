@echo off
setlocal enabledelayedexpansion

if "%1"=="" (
    echo Usage: auto-release.bat [version]
    echo Example: auto-release.bat 1.3.2
    exit /b 1
)

set VERSION=%1
echo ==============================================
echo  SCEClient Auto-Release v%VERSION%
echo ==============================================
echo.

echo [1/5] Kiem tra git...
git status --short >nul 2>&1
if errorlevel 1 (
    echo LỖII: Thu muc nay khong phai git repository.
    echo Chay: git init ^&^& git remote add origin https://github.com/ourstorycomic/SCEClient.git
    exit /b 1
)

echo [2/5] Cap nhat version trong build.gradle...
powershell -Command "(Get-Content build.gradle) -replace '^version = .*', ('version = ' + [char]34 + '%VERSION%' + [char]34) | Set-Content build.gradle"

echo [3/5] Cap nhat CURRENT_VERSION trong UpdateChecker.java...
powershell -Command "(Get-Content 'src/main/java/me/ethan/sceclient/updater/UpdateChecker.java') -replace 'CURRENT_VERSION = .*', ('CURRENT_VERSION = ' + [char]34 + '%VERSION%' + [char]34 + ';') | Set-Content 'src/main/java/me/ethan/sceclient/updater/UpdateChecker.java'"

echo [4/5] Commit + Tag...
git add build.gradle "src/main/java/me/ethan/sceclient/updater/UpdateChecker.java"
git diff --cached --quiet
if errorlevel 1 (
    git commit -m "Release v%VERSION%"
) else (
    echo Khong co thay doi de commit, tiep tuc tao tag...
)

:: Xoa tag cu neu da ton tai (de re-tag)
git tag -d "v%VERSION%" >nul 2>&1
git push origin ":refs/tags/v%VERSION%" >nul 2>&1

git tag "v%VERSION%"
if errorlevel 1 (
    echo LOI: Khong the tao tag v%VERSION%
    exit /b 1
)

echo [5/5] Push len GitHub (se kich hoat GitHub Actions)...
git push origin main
git push origin "v%VERSION%"
if errorlevel 1 (
    echo LOI: Push that bai! Kiem tra:
    echo  - Ket noi internet
    echo  - Quyen push vao repo
    exit /b 1
)

echo.
echo ==============================================
echo  HOAN THANH! GitHub Actions dang chay...
echo ==============================================
echo.
echo Kiem tra tien trinh tai:
echo   Actions  : https://github.com/ourstorycomic/SCEClient/actions
echo   Releases : https://github.com/ourstorycomic/sceclient-releases/releases
echo.
echo Luu y: Neu Actions that bai, dung script local:
echo   powershell -File release-local.ps1 -Version %VERSION%
echo.

pause