@echo off
echo 🚀 Setup repo sceclient-releases...

REM Clone repo releases về thư mục riêng
if not exist "sceclient-releases" (
    echo 📥 Clone repo sceclient-releases...
    git clone https://github.com/ourstorycomic/sceclient-releases.git
) else (
    echo 📁 Repo đã tồn tại, pull latest...
    cd sceclient-releases
    git pull origin main
    cd ..
)

cd sceclient-releases

REM Tạo README.md cơ bản
echo 📝 Tạo README.md...
echo # SCE Client Releases > README.md
echo. >> README.md
echo This repository contains releases for SCE Client. >> README.md
echo. >> README.md
echo ## Auto Update >> README.md
echo This client has built-in auto-update functionality. >> README.md

REM Tạo .gitignore
echo 📝 Tạo .gitignore...
echo *.log > .gitignore
echo *.tmp >> .gitignore
echo .DS_Store >> .gitignore

REM Commit initial setup
git add .
git commit -m "Initial setup for releases repository" || echo "No changes to commit"
git push origin main

cd ..

echo ✅ Setup hoàn tất!
echo 📁 Repo releases tại: sceclient-releases/
echo 🔗 GitHub: https://github.com/ourstorycomic/sceclient-releases
pause