# Zips the project (without build output) into ..\Magic mod backups\maxi-<date>.zip
$root = Split-Path $PSScriptRoot -Parent
$dest = Join-Path (Split-Path $root -Parent) 'Magic mod backups'
New-Item -ItemType Directory -Force $dest | Out-Null
$stamp = Get-Date -Format 'yyyy-MM-dd_HHmm'
$tmp = Join-Path $env:TEMP "maxi-backup-$stamp"
robocopy $root $tmp /E /XD build .gradle run run2 run3 run-server .claude /NFL /NDL /NJH /NJS | Out-Null
Compress-Archive -Path "$tmp\*" -DestinationPath (Join-Path $dest "maxi-v3-$stamp.zip") -Force
Remove-Item $tmp -Recurse -Force
Write-Output "Backup: maxi-v3-$stamp.zip"
