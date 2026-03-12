@echo off
echo 🚀 Tạo release thủ công để test...

REM Build JAR local
echo 📦 Build JAR...
call gradlew clean jar --no-daemon

REM Kiểm tra file JAR
if not exist "build\libs\*.jar" (
    echo ❌ Không tìm thấy file JAR
    pause
    exit /b 1
)

echo ✅ Build thành công!
echo 📁 File JAR tại: build\libs\
dir build\libs\*.jar

echo.
echo 📋 Bước tiếp theo:
echo 1. Vào: https://github.com/ourstorycomic/SCEClient/releases/new
echo 2. Tag: v1.2.7
echo 3. Title: SCE Client 1.2.7
echo 4. Upload file JAR từ build\libs\
echo 5. Click "Publish release"

pause