# Films the Fate path showcase: one short scene per ability on the demo stage, joined into one clip.
# Usage: tools\showcase-fate.ps1 [-Calamity] [-Out releases\fate-showcase.mp4] [-Only fate_send,fate_burden]
# -Calamity films the terrain calamities (fate_calamity_<id>, forced on the middle foe) instead of the skills.
param([string]$Out = "", [string[]]$Only = @(), [switch]$Calamity)
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:TEMP $(if ($Calamity) { "maxi_fate_cal" } else { "maxi_fate" })
New-Item -ItemType Directory -Force $dir | Out-Null
# skill, seconds, camera "shot" arguments (angle round the player, 0 = front; distance; look up; camera up), field of view.
# Shots from behind the shoulder: the pointing caster, the spirit beside them and the foes ahead must all be in frame.
$scenes = @(
	@("fate_send", 5, "145 6 0 1.8", 70), @("fate_swap", 5, "145 6 0 1.8", 70), @("fate_trip", 5, "145 6 0 1.8", 70),
	@("fate_burden", 6, "145 7 2 2.6", 72), @("fate_stray", 5, "145 6 0 1.8", 70), @("fate_dread", 6, "145 6 0 1.8", 70),
	@("fate_reckoning", 6, "145 6 0 1.8", 70), @("fate_inevitable", 9, "145 7 1 2.4", 75))
if ($Calamity) {
	# tier III/IV play their own cutscene (client/fate/CalamityCutscene): no film camera, the scene length covers it;
	# the tier II icicles keep the close camera (they only get a camera punch)
	$scenes = @(
		@("fate_calamity_plane_crash", 7, "", 0), @("fate_calamity_meteor", 6, "", 0),
		@("fate_calamity_container", 7, "", 0), @("fate_calamity_tornado", 8, "", 0),
		@("fate_calamity_falling_timber", 6, "", 0), @("fate_calamity_flash_flood", 6, "", 0),
		@("fate_calamity_heart_failure", 8, "", 0), @("fate_calamity_icicles", 5, "140 6 1 1.8", 68),
		@("fate_calamity_cave_in", 6, "", 0), @("fate_calamity_mechanical_failure", 5, "", 0))
}
if (-not $Out) { $Out = if ($Calamity) { "releases\fate-calamity.mp4" } else { "releases\fate-showcase.mp4" } }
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
	ffmpeg -y -loglevel error -ss $(if ($Calamity) { 1.5 } else { 0.6 }) -i $raw -c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p $clip
	$list += "file '$clip'"
}
# join every scene clip there is (scenes not refilmed this time keep their last clip)
$list = foreach ($s in $scenes) { $c = Join-Path $dir "$($s[0]).mp4"; if (Test-Path $c) { "file '$c'" } }
$list | Set-Content (Join-Path $dir "list.txt")
ffmpeg -y -loglevel error -f concat -safe 0 -i (Join-Path $dir "list.txt") -c copy (Join-Path $root $Out)
Set-Content -Path $dev -Value @("cine off", "fov reset", "camera back", "hud on")
Write-Output "wrote $Out"
