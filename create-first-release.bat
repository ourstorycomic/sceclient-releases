@echo off
echo Tao release dau tien cho sceclient-releases...

echo 1. Clone repo sceclient-releases...
if not exist "sceclient-releases" (
    git clone https://github.com/ourstorycomic/sceclient-releases.git
)

cd sceclient-releases

echo 2. Copy JAR file...
copy "..\build\libs\S.C.E Client-1.3.0.jar" "SCEClient-1.3.0.jar"

echo 3. Tao commit dau tien...
git add .
git commit -m "First release v1.3.0"

echo 4. Tao tag...
git tag v1.3.0

echo 5. Push len GitHub...
git push origin main
git push origin v1.3.0

echo Done! Gio vao GitHub de tao release tu tag v1.3.0
echo https://github.com/ourstorycomic/sceclient-releases/releases/new?tag=v1.3.0

cd ..
pause