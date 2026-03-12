# test-update-flow.ps1
# Script test cơ chế auto-update hoàn chỉnh:
#   1. Tạo release v1.3.2 trong repo sceclient-releases (bằng JAR v1.3.1 đang có)
#   2. Giữ UpdateChecker.java ở CURRENT_VERSION = "1.3.1"
#   3. Client sẽ thấy 1.3.1 < 1.3.2 và hiển thị thông báo update
#
# CHẠY: .\test-update-flow.ps1

param(
    [string]$TestVersion = "1.3.2"
)

$ErrorActionPreference = "Stop"
$RELEASES_REPO = "ourstorycomic/sceclient-releases"
$GH = ".\gh.exe"

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  SCEClient Update Flow Test" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# ── Bước 1: Lấy token ──────────────────────────────────────────────────────
$token = $env:GH_TOKEN
if (-not $token) {
    $token = $env:GITHUB_RELEASE_TOKEN
}
if (-not $token) {
    Write-Host "Cần GitHub Token để tạo release test." -ForegroundColor Yellow
    Write-Host ""
    Write-Host "Cách lấy token:" -ForegroundColor White
    Write-Host "  1. Vao https://github.com/settings/tokens" -ForegroundColor Gray
    Write-Host "  2. Generate new token (classic)" -ForegroundColor Gray
    Write-Host "  3. Chon scope: public_repo" -ForegroundColor Gray
    Write-Host "  4. Copy token (bat dau bang ghp_...)" -ForegroundColor Gray
    Write-Host ""
    $secureToken = Read-Host "Nhap GitHub Token cua ban" -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureToken)
    $token = [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
}
$env:GH_TOKEN = $token

# ── Bước 2: Xác nhận JAR ────────────────────────────────────────────────────
Write-Host "[1/4] Tim JAR..." -ForegroundColor Cyan
$rawJar = Get-ChildItem "build\libs" -Filter "*.jar" |
          Where-Object { $_.Name -notlike "*-sources*" } |
          Select-Object -First 1
if (-not $rawJar) {
    Write-Error "Khong tim thay JAR trong build\libs\. Hay build truoc: .\gradlew.bat jar"
}
$sizeMB = [math]::Round($rawJar.Length / 1MB, 1)
Write-Host "  JAR hien tai: $($rawJar.Name) ($sizeMB MB)" -ForegroundColor Green

# Chuẩn bị thư mục dist và tạo các artifacts
New-Item -ItemType Directory -Force -Path "dist" | Out-Null
# copy client jar
$distJar = "dist\SCEClient-$TestVersion.jar"
Copy-Item $rawJar.FullName $distJar -Force
Write-Host "  Sao chep jar sang: $distJar" -ForegroundColor Green
# nếu đã build installer, include nó too
$installerSrc = "dist\SCEClient-Installer.jar"
if (Test-Path $installerSrc) {
    $distInstaller = "dist\SCEClient-Installer-$TestVersion.jar"
    Copy-Item $installerSrc $distInstaller -Force
    Write-Host "  Sao chep installer sang: $distInstaller" -ForegroundColor Green
} else {
    Write-Host "  Installer chua duoc xay dung, bo qua." -ForegroundColor Yellow
} 

# ── Bước 3: Xóa release test cũ nếu có ─────────────────────────────────────
Write-Host "[2/4] Kiem tra release cu..." -ForegroundColor Cyan
$prevPref = $ErrorActionPreference
$ErrorActionPreference = "SilentlyContinue"
& $GH release delete "v$TestVersion" --repo $RELEASES_REPO --yes 2>&1 | Out-Null
& $GH api "repos/$RELEASES_REPO/git/refs/tags/v$TestVersion" --method DELETE 2>&1 | Out-Null
$ErrorActionPreference = $prevPref
Write-Host "  Da xoa release cu (neu co)" -ForegroundColor Gray

# ── Bước 4: Tạo release test mới ────────────────────────────────────────────
Write-Host "[3/4] Tao release test v$TestVersion trong $RELEASES_REPO..." -ForegroundColor Cyan

$notes = @"
## SCE Client $TestVersion [TEST RELEASE]

### Noi dung cap nhat:
- Them tinh nang kiem tra auto-update
- Cai thien hieu suat
- Sua loi va nang cao trai nghiem

### Cai dat:
1. Tai file .jar ben duoi
2. Thay the file cu trong .minecraft/versions/SCEClient-1.8.9/
3. Doi ten thanh SCEClient-1.8.9.jar neu can
4. Khoi dong lai Minecraft

> Tuong thich: Minecraft 1.8.9
"@

# build command uploads jar and optional installer
$createArgs = @(
    "v$TestVersion",
    "--repo", $RELEASES_REPO,
    "--title", "SCE Client $TestVersion",
    "--notes", $notes,
    "${distJar}#SCEClient-$TestVersion.jar"
)
if (Test-Path "dist\SCEClient-Installer-$TestVersion.jar") {
    $createArgs += "dist\SCEClient-Installer-$TestVersion.jar#SCEClient-Installer-$TestVersion.jar"
}
& $GH release create @createArgs

if ($LASTEXITCODE -ne 0) {
    Write-Error "Tao release that bai! Kiem tra token va quyen."
}

Write-Host "  Release v$TestVersion da tao xong!" -ForegroundColor Green

# ── Bước 5: Xác nhận và hướng dẫn test ─────────────────────────────────────
Write-Host "[4/4] Kiem tra release..." -ForegroundColor Cyan
$latestRelease = & $GH release view --repo $RELEASES_REPO --json tagName,assets,url | ConvertFrom-Json
Write-Host "  Tag: $($latestRelease.tagName)" -ForegroundColor Green
Write-Host "  Assets: $($latestRelease.assets.Count) file(s)" -ForegroundColor Green

Write-Host ""
Write-Host "========================================" -ForegroundColor Green
Write-Host "  HOAN THANH! Gio thi chay Minecraft." -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Green
Write-Host ""
Write-Host "Client dang chay v1.3.1 (CURRENT_VERSION trong UpdateChecker.java)" -ForegroundColor White
Write-Host "Release moi nhat tren GitHub la v$TestVersion" -ForegroundColor White
Write-Host ""
Write-Host "Khi vao Main Menu:" -ForegroundColor Yellow
Write-Host "  - Client tu dong kiem tra update trong background" -ForegroundColor Gray
Write-Host "  - Sau ~5 giay se hien popup 'Phien ban moi co san!'" -ForegroundColor Gray
Write-Host "  - Bam 'Cap nhat' de download va thay the JAR tu dong" -ForegroundColor Gray
Write-Host ""
Write-Host "Releases: https://github.com/$RELEASES_REPO/releases" -ForegroundColor Cyan
Write-Host ""

# Xóa token khỏi env để bảo mật
Remove-Variable token -ErrorAction SilentlyContinue
$env:GH_TOKEN = $null
