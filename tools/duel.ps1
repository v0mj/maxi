# Two-client test of a player-vs-player ability on the dev server (gradlew runServer + runClient -Puser=Caster -Pjoin=localhost
# + runClient2 -Puser2=Victim). Names both windows, has the caster run "/maxi demo show <Show>" (e.g. bone_storm_pvp: the
# other player is placed on the stage before them) and films both windows at once for Seconds. Writes <Out>_caster.mp4,
# <Out>_victim.mp4 and a side-by-side <Out>_both.mp4 (the caster left). With a third client "Watcher" running (duel-start
# -Watcher) the demo puts it beside the two, spectating, and it is filmed as well (<Out>_watcher.mp4).
param([string]$Show = "bone_storm_pvp", [int]$Seconds = 9, [string]$Out = "$env:TEMP\maxi_duel\duel", [int]$Fps = 30)
$root = Split-Path $PSScriptRoot -Parent
New-Item -ItemType Directory -Force (Split-Path $Out) | Out-Null
function Send-Dev([string]$dir, [string[]]$lines) { Set-Content -Path (Join-Path $root "$dir\maxi_dev.txt") -Value $lines }
Send-Dev "run" "title MaxiCaster", "hud on"
Send-Dev "run2" "title MaxiVictim", "hud on"
$watch = @(Get-Process javaw, java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -match 'Minecraft|Maxi' }).Count -ge 3
if ($watch) { Send-Dev "run3" "respawn", "title MaxiWatcher", "hud on" }
Start-Sleep -Milliseconds 2500
$a = Start-Process ffmpeg -ArgumentList "-y -loglevel error -f gdigrab -framerate $Fps -t $Seconds -i title=MaxiCaster -vf scale=-2:720 -c:v libx264 -pix_fmt yuv420p `"$($Out)_caster.mp4`"" -PassThru -NoNewWindow
$b = Start-Process ffmpeg -ArgumentList "-y -loglevel error -f gdigrab -framerate $Fps -t $Seconds -i title=MaxiVictim -vf scale=-2:720 -c:v libx264 -pix_fmt yuv420p `"$($Out)_victim.mp4`"" -PassThru -NoNewWindow
Send-Dev "run" "/maxi demo show $Show"
if ($watch) {
	# the demo puts the bystander beside the two (spectating)
	$w = Start-Process ffmpeg -ArgumentList "-y -loglevel error -f gdigrab -framerate $Fps -t $Seconds -i title=MaxiWatcher -vf scale=-2:720 -c:v libx264 -pix_fmt yuv420p `"$($Out)_watcher.mp4`"" -PassThru -NoNewWindow
}
$a.WaitForExit(); $b.WaitForExit(); if ($watch) { $w.WaitForExit() }
ffmpeg -y -loglevel error -i "$($Out)_caster.mp4" -i "$($Out)_victim.mp4" -filter_complex "[0]scale=-2:540[l];[1]scale=-2:540[r];[l][r]hstack=inputs=2" -c:v libx264 -pix_fmt yuv420p "$($Out)_both.mp4"
"wrote $($Out)_both.mp4"
