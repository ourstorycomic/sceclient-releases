@echo off
echo ⏳ Đợi 10 giây để GitHub cập nhật...
timeout /t 10 /nobreak > nul

echo 🔍 Testing auto-update API...
powershell -Command "try { $r = Invoke-RestMethod 'https://api.github.com/repos/ourstorycomic/SCEClient/releases/latest'; Write-Host '✅ SUCCESS!' -ForegroundColor Green; Write-Host 'Version:' $r.tag_name -ForegroundColor White; Write-Host 'Download:' $r.assets[0].browser_download_url -ForegroundColor Cyan } catch { Write-Host '❌ FAILED: Still no release' -ForegroundColor Red }"

pause