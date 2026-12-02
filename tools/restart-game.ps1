# Closes the running dev client (so the world saves) and reopens it in the newest world.
$ErrorActionPreference = 'SilentlyContinue'
$root = Split-Path $PSScriptRoot -Parent
Get-Process javaw, java | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | ForEach-Object { $_.CloseMainWindow() | Out-Null }
Start-Sleep -Seconds 6
Get-Process javaw, java | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Stop-Process -Force
$saves = Join-Path $root 'run\saves'
$world = Get-ChildItem $saves -Directory | Sort-Object LastWriteTime -Descending | Select-Object -First 1
Set-Location $root
# the new game window grabs focus when it opens: a watcher hands it back to the window the user is working in
. "$PSScriptRoot\nofocus.ps1"
$userWin = Get-Foreground
Start-Process powershell -ArgumentList '-NoProfile','-ExecutionPolicy','Bypass','-File',"$PSScriptRoot\keep-focus.ps1",'-Hwnd',[long]$userWin -WindowStyle Hidden
if ($world) { & .\gradlew.bat runClient "-Pworld=$($world.Name)" } else { & .\gradlew.bat runClient }
