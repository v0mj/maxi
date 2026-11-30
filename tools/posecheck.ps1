# Pose check: copies the resources, reloads them in the dev client and shoots each named pose from the given cameras
# into one contact sheet. Usage: tools\posecheck.ps1 -Poses t_b0,t_b1 -Cams profile,close -Out sheet.png
param([string[]]$Poses, [string[]]$Cams = @("profile", "close"), [string]$Out = "posecheck.png", [switch]$NoReload)
$root = Split-Path $PSScriptRoot -Parent
$tmp = Join-Path $env:TEMP "maxi_pose"; New-Item -ItemType Directory -Force $tmp | Out-Null
if (-not $NoReload) {
	Push-Location $root; & .\gradlew.bat processResources -q | Out-Null; Pop-Location
	& (Join-Path $PSScriptRoot "snap.ps1") -Out (Join-Path $tmp "x.png") -Commands "reload" -Wait 9000 | Out-Null
}
$in = @()
foreach ($c in $Cams) {
	& (Join-Path $PSScriptRoot "snap.ps1") -Out (Join-Path $tmp "x.png") -Commands "hud off", "cine $c" -Wait 1500 | Out-Null
	foreach ($p in $Poses) {
		$f = Join-Path $tmp "$c-$p.png"
		& (Join-Path $PSScriptRoot "snap.ps1") -Out $f -Commands "/maxi demo show pose_$p" -Wait 2600 | Out-Null
		$in += "-i"; $in += $f
	}
}
$n = $Poses.Count * $Cams.Count; $fl = ""; $lay = @()
for ($i = 0; $i -lt $n; $i++) {
	$fl += "[$i]crop=ih*0.75:ih*0.75:(iw-ih*0.75)/2:ih*0.08,scale=320:320[v$i];"
	$lay += "$(($i % $Poses.Count) * 320)_$([math]::Floor($i / $Poses.Count) * 320)"
}
$fl += ((0..($n - 1) | ForEach-Object { "[v$_]" }) -join "") + "xstack=inputs=$($n):layout=$($lay -join '|')"
ffmpeg -y -loglevel error @in -filter_complex $fl $Out
Write-Output "wrote $Out"
