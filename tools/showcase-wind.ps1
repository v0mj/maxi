# Films the Wind path showcase: one short scene per ability on the demo stage, joined into one clip.
# Usage: tools\showcase-wind.ps1 -Out releases\wind-showcase.mp4 [-Only wind_tornado,wind_form]
param([string]$Out = "releases\wind-showcase.mp4", [string[]]$Only = @())
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:TEMP "maxi_wind"
New-Item -ItemType Directory -Force $dir | Out-Null
# skill, seconds, camera "shot" arguments (angle round the player, 0 = front; distance; look up; camera up), field of view.
# Close shots, camera a little above: the models and the ground effects are the point.
$scenes = @(
	@("wind_m1", 6, "140 6 0 1.6", 60), @("wind_dash", 5, "90 9 1 2", 65), @("wind_ward", 6, "150 6 0 1.8", 60),
	@("wind_breath", 7, "120 7 0 1.8", 60), @("wind_sickle", 6, "150 9 1 2", 65), @("wind_tornado", 9, "150 13 4 3", 70),
	@("wind_burst", 6, "150 10 3 3", 70), @("wind_tornado_storm", 9, "150 15 5 4", 75), @("wind_form", 9, "150 8 2 2.4", 65),
	@("wind_spirit", 8, "150 8 1 2", 65), @("wind_vacuum", 7, "150 11 3 3", 70), @("wind_secret", 5, "160 5 0 1.6", 60),
	@("wind_sonic", 6, "120 10 2 2.4", 65), @("wind_crown", 9, "150 10 4 3", 70))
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
