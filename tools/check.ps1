# Acceptance stills: shoots large, sharp pictures of the player in the running dev client into one contact sheet, so a
# change can be judged from a picture (knees bent, weapon in the hand, nothing in the body).
#
#   tools\check.ps1 -Shots pose_charge_bone,pose_nature_grove -Cams side,front -At 800,1600 -Out check.png
#   tools\check.ps1 -HoldKey B -Cams side,front -At 600,1500 -Out bstance.png     (real input: holds the key)
#
# -Shots   /maxi demo show <name> per tile row (re-triggered for every time in -At)
# -HoldKey a letter key held down instead (e.g. B for the charge stance); stills taken while it is held
# -Cams    front | side (player's right) | back | left, or an angle in degrees round the body (0 = front)
# -At      milliseconds after the trigger at which a still is taken
# -Fov    field of view (default 30; raise it to see an effect high above)
# -Dist    camera distance in blocks (8 shows the whole body); the dev "shot" camera looks at the chest with a 30° field of view, so the
#          player fills the frame (the player's own field of view is put back afterwards)
param([string[]]$Shots = @(), [string]$HoldKey = "", [string[]]$Cams = @("side", "front"), [int[]]$At = @(1200, 2400),
      [string]$Out = "check.png", [int]$Tile = 600, [double]$Dist = 8, [int]$Fov = 30)
$root = Split-Path $PSScriptRoot -Parent
$ANGLE = @{ front = 0; side = 90; right = 90; back = 180; left = 270 }
$proc = Get-Process javaw, java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Select-Object -First 1
if (-not $proc) { Write-Error "Minecraft window not found (tools\restart-game.ps1 first)"; exit 1 }
Add-Type @"
using System; using System.Runtime.InteropServices;
public class MaxiCheck { [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
 [DllImport("user32.dll")] public static extern void keybd_event(byte vk, byte scan, uint flags, UIntPtr extra);
 [DllImport("user32.dll")] public static extern uint MapVirtualKey(uint code, uint type); }
"@
$title = $proc.MainWindowTitle
$tmp = Join-Path $env:TEMP "maxi_check"; New-Item -ItemType Directory -Force $tmp | Out-Null
Get-ChildItem $tmp -Filter *.png | Remove-Item
function Send-Dev([string[]]$c) { Set-Content -Path (Join-Path $root "run\maxi_dev.txt") -Value $c }
function Grab([string]$file) {
	ffmpeg -y -loglevel error -f gdigrab -i "title=$title" -frames:v 1 -vf "crop=ih:ih:(iw-ih)/2:0,scale=$($Tile):$($Tile)" $file
}
# demo stills come from the game's own framebuffer (dev "snap <name> <ticks>", run/screenshots): a window capture of an OpenGL
# window covered by other windows hands back a stale frame, and a screen capture would show the user's windows
function Snap([string]$file, [string]$name) {
	$src = Join-Path $root "run\screenshots\$name.png"
	for ($i = 0; $i -lt 40 -and -not (Test-Path $src); $i++) { Start-Sleep -Milliseconds 100 }
	ffmpeg -y -loglevel error -i $src -vf "crop=ih:ih:(iw-ih)/2:0,scale=$($Tile):$($Tile)" $file
	Remove-Item $src -ErrorAction SilentlyContinue
}
$rows = if ($HoldKey) { @("key_$HoldKey") } else { $Shots }
if ($rows.Count -eq 0) { Write-Error "give -Shots or -HoldKey"; exit 1 }
. "$PSScriptRoot\nofocus.ps1"
Show-NoFocus $proc  # never focus the game; only -HoldKey (real input) needs focus
$userWin = Get-Foreground
$files = @()
try {
	foreach ($cam in $Cams) {
		$a = if ($ANGLE.ContainsKey($cam)) { $ANGLE[$cam] } else { [double]$cam }
		Send-Dev "resume", "hud off", "fov $Fov", "shot $a $Dist"; Start-Sleep -Milliseconds 1500
		foreach ($r in $rows) {
			if ($HoldKey) {
				$vk = [byte][char]$HoldKey.ToUpper(); $sc = [byte][MaxiCheck]::MapVirtualKey($vk, 0)
				[MaxiCheck]::SetForegroundWindow($proc.MainWindowHandle) | Out-Null
				[MaxiCheck]::keybd_event($vk, $sc, 0, [UIntPtr]::Zero)
				$t0 = [Diagnostics.Stopwatch]::StartNew()
				foreach ($ms in $At) {
					Start-Sleep -Milliseconds ([Math]::Max(0, $ms - $t0.ElapsedMilliseconds))
					$f = Join-Path $tmp "$cam-$r-$ms.png"; Grab $f; $files += $f
				}
				[MaxiCheck]::keybd_event($vk, $sc, 2, [UIntPtr]::Zero)
				Set-Foreground $userWin  # real key input needed focus: give it straight back
				Start-Sleep -Milliseconds 1500
			} else {
				foreach ($ms in $At) {
					$name = "chk_$([guid]::NewGuid().ToString('N').Substring(0, 8))"
					Send-Dev "resume", "/maxi demo show $r", "snap $name $([Math]::Max(1, [int]($ms / 50)))"
					Start-Sleep -Milliseconds ($ms + 1500)
					$f = Join-Path $tmp "$cam-$r-$ms.png"; Snap $f $name; $files += $f
					Start-Sleep -Milliseconds 2500
				}
			}
		}
	}
} finally {
	Send-Dev "resume", "cine off", "fov reset", "camera back", "hud on"
}
# one row per camera and shot, one column per time
$cols = $At.Count; $n = $files.Count; $in = @(); $lay = @()
for ($i = 0; $i -lt $n; $i++) { $in += "-i"; $in += $files[$i]; $lay += "$(($i % $cols) * $Tile)_$([math]::Floor($i / $cols) * $Tile)" }
if ($n -eq 1) { Copy-Item $files[0] $Out -Force }
else { ffmpeg -y -loglevel error @in -filter_complex "$((0..($n - 1) | ForEach-Object { "[$_]" }) -join '')xstack=inputs=$($n):layout=$($lay -join '|')" $Out }
Write-Output "wrote $Out ($n stills: rows = $($Cams -join ', ') x $($rows -join ', '), columns = $($At -join ', ') ms)"
