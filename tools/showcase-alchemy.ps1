# Films the Alchemist showcase: one short scene per ability on the demo stage, joined into one clip.
# Usage: tools\showcase-alchemy.ps1 -Out releases\alchemy-showcase.mp4 [-Only alchemy_cauldron,alchemy_stone]
param([string]$Out = "releases\alchemy-showcase.mp4", [string[]]$Only = @())
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:TEMP "maxi_alchemy"
New-Item -ItemType Directory -Force $dir | Out-Null
# skill, seconds, camera
$scenes = @(
	@("alchemy_vial", 5, "mid"), @("alchemy_catalyst", 6, "orbit"), @("alchemy_cauldron", 8, "orbit"), @("alchemy_transmute", 6, "mid"),
	@("alchemy_elixir", 5, "close"), @("alchemy_stone", 8, "close"), @("alchemy_homunculus", 6, "mid"), @("alchemy_acidrain", 7, "orbit"))
$dev = Join-Path $root "run\maxi_dev.txt"
$list = @()
foreach ($s in $scenes) {
	if ($Only.Count -gt 0 -and $Only -notcontains $s[0]) { continue }
	# set the stage first, so the clip never shows the previous scene
	Set-Content -Path $dev -Value @("hud off", "/time set 13000", "/maxi demo show reset")
	Start-Sleep -Milliseconds 1500
	$raw = Join-Path $dir "$($s[0])_raw.mp4"
	$clip = Join-Path $dir "$($s[0]).mp4"
	& (Join-Path $PSScriptRoot "film.ps1") -Out $raw -Seconds ($s[1] + 1) -Commands @("cine $($s[2])", "/maxi demo show $($s[0])") | Out-Null
	ffmpeg -y -loglevel error -ss 0.6 -i $raw -c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p $clip
	$list += "file '$clip'"
}
# join every scene clip there is (scenes not refilmed this time keep their last clip)
$list = foreach ($s in $scenes) { $c = Join-Path $dir "$($s[0]).mp4"; if (Test-Path $c) { "file '$c'" } }
$list | Set-Content (Join-Path $dir "list.txt")
ffmpeg -y -loglevel error -f concat -safe 0 -i (Join-Path $dir "list.txt") -c copy (Join-Path $root $Out)
Set-Content -Path $dev -Value @("cine off", "hud on")
Write-Output "wrote $Out"
