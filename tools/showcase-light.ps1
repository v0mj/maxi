# Films a showcase of every Light ability: one short scene each from its own camera angle,
# at night on a dark stage in the sky, cut into one plain video (no bars, no text).
# Needs the dev client running in a world. Usage: tools\showcase-light.ps1 -Out releases\licht-showcase.mp4
param([string]$Out = "licht-showcase.mp4", [switch]$EncodeOnly)
$root = Split-Path $PSScriptRoot -Parent
$dev = Join-Path $root "run\maxi_dev.txt"
$work = Join-Path $env:TEMP "maxi_showcase"
New-Item -ItemType Directory -Force $work | Out-Null
if (-not $EncodeOnly) { Remove-Item "$work\*" -Force -ErrorAction SilentlyContinue }

# skill, camera, seconds, title ("" = intro card)
$scenes = @(
	@("light_dawn", "orbit", 4.0, ""),
	@("light_ray", "side", 4.5, "Lichtfinger"),
	@("light_ray", "low", 4.0, "Lichtfinger"),
	@("light_flash", "close", 3.5, "Blendlicht"),
	@("light_prism", "high", 5.5, "Lichtregen"),
	@("light_prism", "side", 4.5, "Lichtregen"),
	@("light_dash", "side", 4.5, "Lichttritt"),
	@("m1", "close", 5.0, "Lichtschwert"),
	@("light_lance", "close", 4.5, "Bogenhieb"),
	@("light_mirror", "high", 4.5, "Spiegelsprung"),
	@("light_halo", "close", 4.0, "Heiligenschein"),
	@("light_beam", "side", 4.5, "Lichtlaser"),
	@("light_dawn", "close", 4.0, "Morgenröte"),
	@("light_sun", "high", 7.0, "Lichtsturm"),
	@("light_flight", "side", 7.0, "Lichtflug")
)

# the stage: night, no HUD, a fixed spot in the sky the camera works round
if (-not $EncodeOnly) {
	Set-Content $dev @("hud off", "/time set 18000", "/maxi demo show reset", "/maxi demo show light_flash")
	Start-Sleep 4
	Set-Content $dev @("cine anchor")
	Start-Sleep 2
}

$i = 0
$list = @()
foreach ($s in $scenes) {
	$i++
	$raw = Join-Path $work ("raw{0:D2}.mp4" -f $i)
	if (-not $EncodeOnly) { & (Join-Path $PSScriptRoot "film.ps1") -Out $raw -Seconds ([int][math]::Ceiling($s[2])) -Commands @("/maxi demo show $($s[0])", "cine $($s[1])") | Out-Null }
	$clip = Join-Path $work ("clip{0:D2}.mp4" -f $i)
	$d = $s[2]
	$fo = $d - 0.35
	# plain cut: just the effects, short fades between scenes (no bars, no titles)
	$vf = "trim=0:$d,setpts=PTS-STARTPTS,fade=t=in:st=0:d=0.3,fade=t=out:st=${fo}:d=0.3"
	ffmpeg -y -loglevel error -i $raw -vf $vf -an -c:v libx264 -preset slow -crf 22 -pix_fmt yuv420p -r 30 $clip
	$list += "file '$($clip -replace '\\','/')'"
	if (-not $EncodeOnly) { Start-Sleep 1 }
}
if (-not $EncodeOnly) { Set-Content $dev @("cine off", "cine unanchor", "hud on", "/maxi demo show cleanup") }
Set-Content (Join-Path $work "list.txt") $list
ffmpeg -y -loglevel error -f concat -safe 0 -i (Join-Path $work "list.txt") -c copy -movflags +faststart $Out
Write-Output "wrote $Out"
