# Films the Life path showcase: one short scene per ability on the demo stage, joined into one clip.
# Usage: tools\showcase-life.ps1 -Out releases\life-showcase.mp4 [-Only nature_lifetree,nature_giant]
param([string]$Out = "releases\life-showcase.mp4", [string[]]$Only = @())
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:TEMP "maxi_life"
New-Item -ItemType Directory -Force $dir | Out-Null
# skill, seconds, camera "shot" arguments (angle round the player, 0 = front; distance; look up; camera up), field of view.
# Close shots, camera a little above: the models and the ground effects are the point.
$scenes = @(
	@("nature_m1", 6, "140 6 0 1.6", 60), @("nature_root_grip", 6, "150 7 0 2.2", 60), @("nature_lifetree", 9, "150 13 4 3", 70),
	@("nature_thornwall", 7, "150 12 2 2.5", 70), @("nature_blossom", 7, "160 6 0 1.6", 60), @("nature_giant", 7, "150 11 3 3", 70),
	@("nature_grove", 9, "150 14 6 4", 75), @("nature_rebirth", 9, "150 6 1 1.8", 60), @("nature_spring", 8, "150 10 5 3", 70))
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
