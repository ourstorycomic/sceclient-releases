@echo off
echo 🔄 Re-trigger release cho tag hiện tại...

REM Lấy tag mới nhất
for /f %%i in ('git describe --tags --abbrev=0') do set LATEST_TAG=%%i

echo 📋 Latest tag: %LATEST_TAG%

REM Xóa tag local và remote
echo 🗑️ Xóa tag cũ...
git tag -d %LATEST_TAG%
git push origin :refs/tags/%LATEST_TAG%

REM Tạo lại tag
echo 🏷️ Tạo lại tag...
git tag -a "%LATEST_TAG%" -m "Re-trigger release %LATEST_TAG%"
git push origin "%LATEST_TAG%"

echo ✅ Đã re-trigger tag %LATEST_TAG%
echo 🔗 Kiểm tra Actions: https://github.com/ourstorycomic/SCEClient/actions

pause