# release-local.ps1
# Build JAR locally and upload directly to GitHub Releases (sceclient-releases repo)
# Use this as a backup when GitHub Actions fails.
#
# SETUP (one-time):
#   $env:GITHUB_RELEASE_TOKEN = "ghp_yourtoken..."   # PAT with Contents write on sceclient-releases
#   # Or save permanently:
#   [System.Environment]::SetEnvironmentVariable("GITHUB_RELEASE_TOKEN","ghp_...", "User")
#
# USAGE:
#   .\release-local.ps1 -Version 1.3.2
#   .\release-local.ps1 -Version 1.3.2 -Notes "Fix crash on startup"

param(
    [Parameter(Mandatory=$true)]
    [string]$Version,

    [string]$Notes = "Release automatique via script local."
)

$ErrorActionPreference = "Stop"
$RELEASES_REPO = "ourstorycomic/sceclient-releases"

# ── 1. Token ────────────────────────────────────────────────────────────────
$Token = $env:GITHUB_RELEASE_TOKEN
if (-not $Token) {
    Write-Error @"
ERREUR: Variable GITHUB_RELEASE_TOKEN manquante.

Cach thiet lap:
  `$env:GITHUB_RELEASE_TOKEN = 'ghp_xxxxxxxxxxxxxxxxxxxxxxxx'

Cach tao token:
  1. Vao https://github.com/settings/tokens
  2. Generate new token (classic)
  3. Ten: 'SCEClient Release'
  4. Chon scope: repo (hoac chi Contents: write)
  5. Copy token va set vao env var tren
"@
}

$Headers = @{
    Authorization = "Bearer $Token"
    Accept        = "application/vnd.github+json"
    "X-GitHub-Api-Version" = "2022-11-28"
}

# ── 2. Build ─────────────────────────────────────────────────────────────────
Write-Host "`n[1/4] Cap nhat version -> $Version" -ForegroundColor Cyan

# Update build.gradle (without BOM to avoid Gradle issues)
$utf8NoBOM = New-Object System.Text.UTF8Encoding($false)
$content = Get-Content build.gradle
$newContent = $content -replace '^version = ".*"', "version = `"$Version`""
[System.IO.File]::WriteAllLines((Resolve-Path build.gradle), $newContent, $utf8NoBOM)

# Update UpdateChecker.java
$ucPath = "src\main\java\me\ethan\sceclient\updater\UpdateChecker.java"
# Update UpdateChecker.java (without BOM)
if (Test-Path $ucPath) {
    $content = Get-Content $ucPath
    $newContent = $content -replace 'CURRENT_VERSION = "[^"]*"', "CURRENT_VERSION = `"$Version`""
    [System.IO.File]::WriteAllLines((Resolve-Path $ucPath), $newContent, $utf8NoBOM)
}

Write-Host "[2/4] Building JAR..." -ForegroundColor Cyan
.\gradlew.bat jar --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Build failed! Check output above." }

# Find JAR (no sources)
$rawJar = Get-ChildItem "build\libs" -Filter "*.jar" |
           Where-Object { $_.Name -notlike "*-sources*" } |
           Select-Object -First 1
if (-not $rawJar) { throw "No JAR found in build\libs\" }

# Rename to clean filename without spaces
$distDir = "dist"
New-Item -ItemType Directory -Force -Path $distDir | Out-Null
$distJar = Join-Path $distDir "SCEClient-$Version.jar"
Copy-Item $rawJar.FullName $distJar -Force

$sizeMB = [math]::Round((Get-Item $distJar).Length / 1MB, 2)
Write-Host "  JAR: $distJar ($sizeMB MB)" -ForegroundColor Green

# ── 3. Create GitHub Release ──────────────────────────────────────────────────
$Tag = "v$Version"
if ($Version -match "^[a-zA-Z]") {
    $Tag = $Version
}

Write-Host "[3/4] Tao release $Tag trong $RELEASES_REPO..." -ForegroundColor Cyan

$releaseBody = @"
## SCE Client $Version

### Noi dung cap nhat:
$Notes

### Cai dat:
1. Tai file `.jar` ben duoi
2. Thay the file cu trong `.minecraft/versions/SCEClient-1.8.9/`
3. Doi ten thanh ``SCEClient-1.8.9.jar`` neu can
4. Khoi dong lai Minecraft

> Tuong thich: Minecraft 1.8.9
"@

$releasePayload = @{
    tag_name         = $Tag
    target_commitish = "main"
    name             = "SCE Client $Version"
    body             = $releaseBody
    draft            = $false
    prerelease       = $false
} | ConvertTo-Json -Depth 3

try {
    $release = Invoke-RestMethod `
        -Uri "https://api.github.com/repos/$RELEASES_REPO/releases" `
        -Method POST `
        -Headers $Headers `
        -Body $releasePayload `
        -ContentType "application/json"
    Write-Host "  Release created: $($release.html_url)" -ForegroundColor Green
}
catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 422) {
        Write-Host "  Release $Tag da ton tai, se upload file..." -ForegroundColor Yellow
        $release = Invoke-RestMethod `
            -Uri "https://api.github.com/repos/$RELEASES_REPO/releases/tags/$Tag" `
            -Method GET `
            -Headers $Headers
    }
    else { throw $_ }
}

# ── 4. Upload JAR ─────────────────────────────────────────────────────────────
Write-Host "[4/4] Upload JAR..." -ForegroundColor Cyan

$uploadUrl = $release.upload_url -replace '\{\?name,label\}', ''
$jarName   = "SCEClient-$Version.jar"
$jarBytes  = [System.IO.File]::ReadAllBytes((Resolve-Path $distJar))

try {
    $resp = Invoke-RestMethod `
        -Uri "${uploadUrl}?name=$jarName" `
        -Method POST `
        -Headers $Headers `
        -Body $jarBytes `
        -ContentType "application/java-archive"
    Write-Host "  Uploaded: $($resp.browser_download_url)" -ForegroundColor Green
}
catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 422) {
        Write-Host "  File da ton tai trong release nay." -ForegroundColor Yellow
    }
    else { throw $_ }
}

# ── Done ──────────────────────────────────────────────────────────────────────
Write-Host "`n============================================" -ForegroundColor Green
Write-Host " HOAN THANH! Release v$Version da san sang." -ForegroundColor Green
Write-Host "============================================" -ForegroundColor Green
Write-Host " Releases : https://github.com/$RELEASES_REPO/releases"
Write-Host ""
