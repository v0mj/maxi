# Starts the two-client test: closes running dev games and the dev server, then starts the dev server (run-server,
# its config/fabric_loader_dependencies.json lets Veil load on a server) and two clients, "Caster" (run) and "Victim"
# (run2), which join it, and with -Watcher a third, "Watcher" (run3), who only looks on. Waits until all are in.
# Then: tools/duel.ps1.
param([switch]$Watcher)
$root = Split-Path $PSScriptRoot -Parent
$logs = Join-Path $env:TEMP "maxi_duel"; New-Item -ItemType Directory -Force $logs | Out-Null
Get-Process javaw, java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' -or $_.MainWindowTitle -like 'Maxi*' } | ForEach-Object { $_.CloseMainWindow() | Out-Null }
Start-Sleep -Seconds 6
Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe'" | Where-Object { $_.CommandLine -match 'KnotServer|KnotClient|net.fabricmc.devlaunchinjector' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
Start-Sleep -Seconds 2
foreach ($d in "run2", "run3") { if (-not (Test-Path "$root\$d\options.txt")) { New-Item -ItemType Directory -Force "$root\$d" | Out-Null; Copy-Item "$root\run\options.txt" "$root\$d\options.txt" } }
$slog = Join-Path $logs "server.log"
Start-Process -FilePath "$root\gradlew.bat" -ArgumentList "runServer" -WorkingDirectory $root -RedirectStandardOutput $slog -RedirectStandardError "$logs\server.err" -WindowStyle Hidden
for ($i = 0; $i -lt 120 -and -not (Select-String -Path $slog -Pattern 'Done \(' -Quiet -ErrorAction SilentlyContinue); $i++) { Start-Sleep 2 }
Start-Process -FilePath "$root\gradlew.bat" -ArgumentList "runClient", "-Puser=Caster", "-Pjoin=localhost" -WorkingDirectory $root -RedirectStandardOutput "$logs\caster.log" -RedirectStandardError "$logs\caster.err" -WindowStyle Hidden
for ($i = 0; $i -lt 120 -and -not (Select-String -Path $slog -Pattern 'Caster joined' -Quiet); $i++) { Start-Sleep 2 }
Start-Process -FilePath "$root\gradlew.bat" -ArgumentList "runClient2", "-Puser2=Victim" -WorkingDirectory $root -RedirectStandardOutput "$logs\victim.log" -RedirectStandardError "$logs\victim.err" -WindowStyle Hidden
for ($i = 0; $i -lt 120 -and -not (Select-String -Path $slog -Pattern 'Victim joined' -Quiet); $i++) { Start-Sleep 2 }
if ($Watcher) {
	Start-Process -FilePath "$root\gradlew.bat" -ArgumentList "runClient3" -WorkingDirectory $root -RedirectStandardOutput "$logs\watcher.log" -RedirectStandardError "$logs\watcher.err" -WindowStyle Hidden
	for ($i = 0; $i -lt 120 -and -not (Select-String -Path $slog -Pattern 'Watcher joined' -Quiet); $i++) { Start-Sleep 2 }
}
Select-String -Path $slog -Pattern 'joined the game' | ForEach-Object { $_.Line }
