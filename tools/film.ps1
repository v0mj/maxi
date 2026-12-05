# Films the running dev client: writes dev commands for DevHook and records from inside the game (DevHook "rec": every finished
# frame at 30 fps from the game's own framebuffer, so it films while other windows cover the game and never captures them).
# Usage: tools\film.ps1 -Out film.mp4 -Seconds 30 -Commands "camera back","/maxi demo thread"
param([string]$Out = "film.mp4", [int]$Seconds = 30, [string[]]$Commands = @())
$root = Split-Path $PSScriptRoot -Parent
$proc = Get-Process javaw, java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Select-Object -First 1
if (-not $proc) { Write-Error "Minecraft window not found"; exit 1 }
# never focus the game (the user works in other apps): only un-minimize it without activating (a minimized game draws nothing)
. "$PSScriptRoot\nofocus.ps1"
Show-NoFocus $proc

$name = "film_$([guid]::NewGuid().ToString('N').Substring(0, 8))"
$dir = Join-Path $root "run\rec\$name"
Set-Content -Path (Join-Path $root "run\maxi_dev.txt") -Value (@("rec $name $Seconds") + $Commands)
$deadline = (Get-Date).AddSeconds($Seconds + 40)
while (-not (Test-Path (Join-Path $dir "done")) -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 300 }
if (-not (Test-Path (Join-Path $dir "done"))) { Write-Error "no recording came back (is the game running and not minimized?)"; exit 1 }
# slots the game missed (a slow frame) get the frame before, so the clip keeps real time
$frames = Get-ChildItem $dir -Filter *.png | Sort-Object Name
if ($frames.Count -eq 0) { Write-Error "recording is empty"; exit 1 }
$max = [int]$frames[-1].BaseName
$prev = $null
for ($i = 0; $i -le $max; $i++) {
	$f = Join-Path $dir ("{0:D5}.png" -f $i)
	if (Test-Path $f) { $prev = $f } elseif ($prev) { Copy-Item $prev $f }
}
$first = [int]$frames[0].BaseName
ffmpeg -y -loglevel error -framerate 30 -start_number $first -i (Join-Path $dir "%05d.png") -vf "scale=1280:-2" -c:v libx264 -preset slow -crf 27 -pix_fmt yuv420p -movflags +faststart $Out
Remove-Item $dir -Recurse -Force -ErrorAction SilentlyContinue
Write-Output "wrote $Out"
