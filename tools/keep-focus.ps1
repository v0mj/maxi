# Started by restart-game.ps1: waits until the new Minecraft window opens (which grabs focus) and hands focus straight back
# to the window the user was working in. Gives up after 4 minutes.
param([long]$Hwnd)
. "$PSScriptRoot\nofocus.ps1"
$h = [IntPtr]$Hwnd
for ($i = 0; $i -lt 240; $i++) {
	Start-Sleep -Seconds 1
	$mc = Get-Process javaw, java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Select-Object -First 1
	if ($mc -and [MaxiWin]::GetForegroundWindow() -eq $mc.MainWindowHandle) { Set-Foreground $h; Start-Sleep -Seconds 2; Set-Foreground $h }
	if ($mc -and $mc.MainWindowTitle -like '*Singleplayer*') { Start-Sleep -Seconds 3; if ([MaxiWin]::GetForegroundWindow() -eq $mc.MainWindowHandle) { Set-Foreground $h }; break }
}
