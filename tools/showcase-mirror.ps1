# Films the Mirror path showcase: one short scene per ability on the demo stage, joined into one clip.
# Usage: tools\showcase-mirror.ps1 [-Out releases\mirror-showcase.mp4] [-Only mirror_parry,mirror_wall]
param([string]$Out = "releases\mirror-showcase.mp4", [string[]]$Only = @())
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:TEMP "maxi_mirror"
New-Item -ItemType Directory -Force $dir | Out-Null
# skill, seconds, camera "shot" arguments (angle round the player, 0 = front; distance; look up; camera up), field of view.
# Shots from behind the shoulder: the caster, the chrome and the foes ahead must all be in frame.
$scenes = @(
	@("mirror_parry", 7, "145 3.5 0 1.7", 70), @("mirror_copy_blaze", 5, "145 3.5 0 1.7", 70), @("mirror_copy_warden", 5, "145 3.5 0 1.7", 70),
	@("mirror_doubles", 8, "160 4.5 1 1.9", 72), @("mirror_shards", 4, "145 3.5 0 1.7", 70), @("mirror_wall", 8, "140 5 1 2", 72),
	@("mirror_lance", 6, "120 4.5 0 1.9", 70), @("mirror_prison", 6, "140 5 1 2", 72), @("mirror_flow", 7, "120 5.5 1 2.1", 75),
	@("mirror_liquid", 10, "150 3.5 0 1.7", 70))
$dev = Join-Path $root "run\maxi_dev.txt"
$list = @()
foreach ($s in $scenes) {
	if ($Only.Count -gt 0 -and $Only -notcontains $s[0]) { continue }
	# set the stage first, so the clip never shows the previous scene
	Set-Content -Path $dev -Value @("hud off", "cine off", "/time set 8000", "/kill @e[type=item]", "/maxi reset @s", "/maxi demo show reset")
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
