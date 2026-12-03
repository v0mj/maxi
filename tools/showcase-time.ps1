# Films the Time path showcase: one short scene per ability on the demo stage, joined into one clip.
# Usage: tools\showcase-time.ps1 -Out releases\time-showcase.mp4 [-Only time_stop,time_stasis]
param([string]$Out = "releases\time-showcase.mp4", [string[]]$Only = @())
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:TEMP "maxi_time"
New-Item -ItemType Directory -Force $dir | Out-Null
# skill, seconds, camera "shot" arguments (angle round the player, 0 = front; distance; look up; camera up), field of view.
# Close shots, camera a little above: the models and the ground effects are the point.
$scenes = @(
	@("time_slow", 5, "150 8 0 2.4", 65), @("time_stasis", 5, "150 6 0 2", 60), @("time_rewind", 5, "160 5 0 1.2", 60),
	@("time_haste", 5, "160 5 0 1.2", 60), @("time_echo", 5, "150 6 0 1.6", 60), @("time_age", 5, "150 6 0 1.6", 60),
	@("time_stop", 7, "150 9 2 3", 70), @("time_dilation", 6, "150 9 2 3", 70))
$dev = Join-Path $root "run\maxi_dev.txt"
$list = @()
foreach ($s in $scenes) {
	if ($Only.Count -gt 0 -and $Only -notcontains $s[0]) { continue }
	# set the stage first, so the clip never shows the previous scene
	Set-Content -Path $dev -Value @("hud off", "cine off", "/time set 8000", "/kill @e[type=item]", "/maxi demo show reset")
	Start-Sleep -Milliseconds 1500
	# the close camera is placed round the player where they stand now: only after the stage reset has moved them there
	Set-Content -Path $dev -Value @("resume", "hud off", "fov $($s[3])", "shot $($s[2])")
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
