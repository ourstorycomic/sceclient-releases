# fix-hardlinks.ps1
# Restores hardlinks in build/sources/main/java that were broken by editors.
# Run this whenever you get "duplicate class" compile errors.

$srcRoot   = "D:\develop\Melon-Client\src\main\java"
$buildRoot = "D:\develop\Melon-Client\build\sources\main\java"

$fixed = 0; $skipped = 0
Get-ChildItem $srcRoot -Recurse -Filter "*.java" | ForEach-Object {
    $rel  = $_.FullName.Substring($srcRoot.Length)
    $dst  = $buildRoot + $rel
    if (-not (Test-Path $dst)) { return }  # file not in build/sources, skip

    # Check if they share the same inode (hardlink)
    $srcId = (fsutil file queryFileID $_.FullName 2>$null)
    $dstId = (fsutil file queryFileID $dst 2>$null)
    if ($srcId -eq $dstId) { $skipped++; return }  # already linked

    # Inode mismatch: re-link
    Remove-Item $dst -Force
    New-Item -ItemType HardLink -Path $dst -Target $_.FullName | Out-Null
    Write-Host "Re-linked: $rel"
    $fixed++
}
Write-Host "Done - fixed $fixed, already-linked $skipped"
