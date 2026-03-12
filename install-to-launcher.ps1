# install-to-launcher.ps1
# Cài JAR hiện tại (v1.3.1) vào Minecraft Launcher để test auto-update
# Client khi launch từ Launcher sẽ gọi GitHub API và thấy v1.3.2 -> hiện popup update
#
# CHẠY: .\install-to-launcher.ps1

param(
    [string]$Version = "1.3.1",
    [string]$MinecraftDir = "$env:APPDATA\.minecraft"
)

$ErrorActionPreference = "Stop"
$versionId  = "SCEClient-1.8.9"
$versionDir = "$MinecraftDir\versions\$versionId"

Write-Host ""
Write-Host "===============================================" -ForegroundColor Cyan
Write-Host "  Cai SCEClient v$Version vao Minecraft Launcher" -ForegroundColor Cyan
Write-Host "===============================================" -ForegroundColor Cyan
Write-Host ""

# Tìm JAR đã build
$rawJar = Get-ChildItem "build\libs" -Filter "*.jar" |
          Where-Object { $_.Name -notlike "*-sources*" } |
          Select-Object -First 1
if (-not $rawJar) {
    Write-Error "Khong tim thay JAR trong build\libs\. Hay build truoc: .\gradlew.bat jar"
}
$sizeMB = [math]::Round($rawJar.Length / 1MB, 1)
Write-Host "[1/3] JAR: $($rawJar.Name) ($sizeMB MB)" -ForegroundColor Green

# Tạo thư mục version
New-Item -ItemType Directory -Force -Path $versionDir | Out-Null

# Copy JAR (đổi tên thành đúng versionId)
$destJar = "$versionDir\$versionId.jar"
Copy-Item $rawJar.FullName $destJar -Force
Write-Host "[2/3] Sao chep JAR -> $destJar" -ForegroundColor Green

# Tạo version.json (Minecraft Launcher cần file này để nhận ra version)
$versionJson = @"
{
  "id": "$versionId",
  "type": "release",
  "time": "$(Get-Date -Format 'yyyy-MM-ddTHH:mm:sszzz')",
  "releaseTime": "$(Get-Date -Format 'yyyy-MM-ddTHH:mm:sszzz')",
  "clientVersion": "$Version",
  "minimumLauncherVersion": 21,
  "mainClass": "net.minecraft.launchwrapper.Launch",
  "minecraftArguments": "--username \${auth_player_name} --version \${version_name} --gameDir \${game_directory} --assetsDir \${assets_root} --assetIndex 1.8 --uuid \${auth_uuid} --accessToken \${auth_access_token} --userProperties \${user_properties} --userType \${user_type} --tweakClass me.ethan.sceclient.launch.sceclientTweaker",
  "libraries": [
    {
      "name": "net.minecraft.launchwrapper:launchwrapper:1.12",
      "url": "https://libraries.minecraft.net/"
    },
    {
      "name": "org.spongepowered:mixin:0.7.11-SNAPSHOT",
      "url": "https://repo.spongepowered.org/maven/"
    }
  ],
  "assets": "1.8",
  "javaVersion": {
    "component": "jre-legacy",
    "majorVersion": 8
  }
}
"@
$versionJson | Set-Content "$versionDir\$versionId.json" -Encoding UTF8
Write-Host "[3/3] Tao version.json" -ForegroundColor Green

Write-Host ""
Write-Host "===============================================" -ForegroundColor Green
Write-Host "  HOAN THANH!" -ForegroundColor Green
Write-Host "===============================================" -ForegroundColor Green
Write-Host ""
Write-Host "Buoc tiep theo:" -ForegroundColor Yellow
Write-Host "  1. Mo Minecraft Launcher (chinh thuc hoac TLauncher)"
Write-Host "  2. Chon version '$versionId'"
Write-Host "  3. Launch - khi vao Main Menu sau ~5 giay se hien popup update"
Write-Host "     (neu da tao release v1.3.2 tren GitHub)"
Write-Host ""
Write-Host "Neu Launcher khong thay version, click 'Add' hoac 'Browse' va chon:"
Write-Host "  $versionDir"
Write-Host ""
