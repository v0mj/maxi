# Compares two pictures (stills or contact sheets) with ffmpeg's SSIM and prints one score: 1.0000 = identical, lower = further apart.
# A different size is not an error: B is scaled to A's size first (and the score says so).
#
#   tools\baseline-diff.ps1 docs\baselines\bone\after_sovereign.png run\snap_now.png
#   tools\baseline-diff.ps1 old.png new.png -Min 0.97          exit code 1 if the score is below 0.97 (a regression gate)
#   tools\baseline-diff.ps1 old.png new.png -Diff diff.png     also writes a picture of where they differ (bright = different)
#
# Exit: 0 ok, 1 score below -Min, 2 a file is missing or ffmpeg failed. Reads only; never touches the game.
param([Parameter(Mandatory = $true)][string]$A, [Parameter(Mandatory = $true)][string]$B, [double]$Min = 0, [string]$Diff = "")
$root = Split-Path $PSScriptRoot -Parent
function Resolve-Pic([string]$p) {
	if (Test-Path $p) { return (Resolve-Path $p).Path }
	$r = Join-Path $root $p
	if (Test-Path $r) { return (Resolve-Path $r).Path }
	return $null
}
$pa = Resolve-Pic $A; $pb = Resolve-Pic $B
if (-not $pa) { Write-Host "baseline-diff: no such file: $A"; exit 2 }
if (-not $pb) { Write-Host "baseline-diff: no such file: $B"; exit 2 }
if (-not (Get-Command ffmpeg -ErrorAction SilentlyContinue) -or -not (Get-Command ffprobe -ErrorAction SilentlyContinue)) { Write-Host "baseline-diff: ffmpeg / ffprobe not on PATH"; exit 2 }

function Get-Size([string]$p) {
	$s = (& ffprobe -v error -select_streams v:0 -show_entries stream=width,height -of csv=p=0 $p 2>$null | Select-Object -First 1)
	if (-not $s -or $s -notmatch '^\d+,\d+$') { return $null }
	$w, $h = $s.Split(','); return @([int]$w, [int]$h)
}
$sa = Get-Size $pa; $sb = Get-Size $pb
if (-not $sa -or -not $sb) { Write-Host "baseline-diff: cannot read the size of a picture"; exit 2 }
$scaled = ($sa[0] -ne $sb[0] -or $sa[1] -ne $sb[1])
$bf = if ($scaled) { "scale=$($sa[0]):$($sa[1]):flags=bicubic,format=yuv444p" } else { "format=yuv444p" }

$out = & ffmpeg -hide_banner -nostats -i $pa -i $pb -lavfi "[0:v]format=yuv444p[a];[1:v]$bf[b];[a][b]ssim" -f null - 2>&1 | Out-String
if ($out -notmatch 'All:([0-9.]+)') { Write-Host "baseline-diff: ffmpeg gave no score:`n$out"; exit 2 }
$score = [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture)

if ($Diff) {
	$d = if ([IO.Path]::IsPathRooted($Diff)) { $Diff } else { Join-Path (Get-Location) $Diff }
	& ffmpeg -y -hide_banner -loglevel error -i $pa -i $pb -lavfi "[0:v]format=rgb24[a];[1:v]$($bf -replace 'yuv444p','rgb24')[b];[a][b]blend=all_mode=difference" -frames:v 1 $d 2>&1 | Out-Null
}

$verdict = if ($score -ge 0.995) { 'same' } elseif ($score -ge 0.95) { 'close' } elseif ($score -ge 0.8) { 'changed' } else { 'very different' }
$note = if ($scaled) { "  (B scaled from $($sb[0])x$($sb[1]) to $($sa[0])x$($sa[1]))" } else { '' }
$inv = [Globalization.CultureInfo]::InvariantCulture
Write-Host ("ssim {0}  {1}{2}" -f $score.ToString('0.0000', $inv), $verdict, $note)
Write-Host ("  A {0}`n  B {1}" -f $pa, $pb)
if ($Diff) { Write-Host "  diff picture: $d" }
if ($score -lt $Min) { Write-Host ("baseline-diff: below the required {0}" -f $Min.ToString('0.0000', $inv)); exit 1 }
exit 0
