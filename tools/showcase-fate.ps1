# Films the Zuendung (bomb path, id "fate") showcase: one short scene per demo on the stage, joined into one clip.
# Usage: tools\showcase-fate.ps1 [-Out releases\fate-showcase.mp4] [-Only fate_blast,fate_blast_big]
param([string]$Out = "", [string[]]$Only = @())
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:TEMP "maxi_fate"
New-Item -ItemType Directory -Force $dir | Out-Null
# demo, seconds, camera "shot" arguments (angle round the player, 0 = front; distance; look up; camera up), field of view.
# Shots from behind the shoulder: the caster and the foes ahead must both be in frame.
$S = "145 7 1 2.2"; $W = "145 9 2 3.0"
$scenes = @(
	@("fate_punchmark", 5, $S, 70), @("fate_itembomb", 7, $W, 72), @("fate_blast", 4, $S, 70), @("fate_bomb", 5, $S, 70), @("fate_seeker", 9, $W, 72), @("fate_bubbles", 6, $S, 70),
	@("fate_jump", 4, "120 9 3 3.0", 75), @("fate_chain", 5, $W, 72), @("fate_coin", 5, $S, 70), @("fate_blast_big", 5, $W, 75),
	@("fate_rain", 7, "145 11 4 4.0", 78), @("fate_twin", 6, $S, 70), @("fate_loop", 10, $W, 75), @("fate_secret", 5, $S, 70))
if (-not $Out) { $Out = "releases\fate-showcase.mp4" }
$dev = Join-Path $root "run\maxi_dev.txt"
$list = @()
foreach ($s in $scenes) {
	if ($Only.Count -gt 0 -and $Only -notcontains $s[0]) { continue }
	# set the stage first, so the clip never shows the previous scene
	Set-Content -Path $dev -Value @("hud off", "cine off", "/time set 8000", "/kill @e[type=item]", "/maxi demo show reset")
	Start-Sleep -Milliseconds 1500
	# the close camera is placed round the player where they stand now: only after the stage reset has moved them there
	$cam = if ($s[2]) { @("fov $($s[3])", "shot $($s[2])") } else { @("cine off", "fov reset", "camera back") }
	Set-Content -Path $dev -Value (@("resume", "hud off") + $cam)
	Start-Sleep -Milliseconds 800
	$raw = Join-Path $dir "$($s[0])_raw.mp4"
	$clip = Join-Path $dir "$($s[0]).mp4"
	& (Join-Path $PSScriptRoot "film.ps1") -Out $raw -Seconds ($s[1] + 1) -Commands @("resume", "/maxi demo show $($s[0])") | Out-Null
	ffmpeg -y -loglevel error -ss 0.6 -i $raw -c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p $clip
	$list += "file '$clip'"
}
# join every scene clip there is (scenes not refilmed this time keep their last clip)
$list = foreach ($s in $scenes) { $c = Join-Path $dir "$($s[0]).mp4"; if (Test-Path $c) { "file '$c'" } }
$list | Set-Content (Join-Path $dir "list.txt")
ffmpeg -y -loglevel error -f concat -safe 0 -i (Join-Path $dir "list.txt") -c copy (Join-Path $root $Out)
Set-Content -Path $dev -Value @("cine off", "fov reset", "camera back", "hud on")
Write-Output "wrote $Out"
