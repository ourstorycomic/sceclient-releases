@echo off
echo 📦 Tạo file JAR giả để test auto-update...

REM Tạo thư mục tạm
mkdir temp_jar 2>nul
cd temp_jar

REM Tạo file manifest
echo Manifest-Version: 1.0 > MANIFEST.MF
echo Main-Class: me.ethan.sceclient.Client >> MANIFEST.MF

REM Tạo file class giả
mkdir me\ethan\sceclient 2>nul
echo // Dummy class for testing > me\ethan\sceclient\Client.java

REM Tạo JAR file
jar cfm ..\SCEClient-1.2.7.jar MANIFEST.MF *

cd ..
rmdir /s /q temp_jar

echo ✅ Tạo xong: SCEClient-1.2.7.jar
echo 📁 File size: 
dir SCEClient-1.2.7.jar

echo.
echo 📋 Bước tiếp theo:
echo 1. Upload file này vào GitHub Release
echo 2. Test auto-update

pause