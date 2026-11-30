# Films the running dev client: writes dev commands for DevHook, records the game window with ffmpeg.
# Usage: tools\film.ps1 -Out film.mp4 -Seconds 30 -Commands "camera back","/maxi demo thread"
param([string]$Out = "film.mp4", [int]$Seconds = 30, [string[]]$Commands = @())
$root = Split-Path $PSScriptRoot -Parent
$proc = Get-Process javaw, java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Select-Object -First 1
if (-not $proc) { Write-Error "Minecraft window not found"; exit 1 }
$title = $proc.MainWindowTitle
# bring the game to the front so the capture is not covered by other windows
Add-Type @"
using System; using System.Runtime.InteropServices;
public class W { [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h); [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c); }
"@
[W]::ShowWindow($proc.MainWindowHandle, 9) | Out-Null
[W]::SetForegroundWindow($proc.MainWindowHandle) | Out-Null
Start-Sleep -Milliseconds 800
$raw = Join-Path $env:TEMP "maxi_raw.mp4"
$ff = Start-Process ffmpeg -ArgumentList @("-y", "-loglevel", "error", "-f", "gdigrab", "-framerate", "30", "-i", "`"title=$title`"", "-t", "$Seconds", "-c:v", "libx264", "-preset", "ultrafast", "-crf", "18", "`"$raw`"") -PassThru -WindowStyle Hidden
Start-Sleep -Milliseconds 500
if ($Commands.Count -gt 0) { Set-Content -Path (Join-Path $root "run\maxi_dev.txt") -Value $Commands }
$ff.WaitForExit()
ffmpeg -y -loglevel error -i $raw -vf "scale=1280:-2,fps=30" -c:v libx264 -preset slow -crf 27 -pix_fmt yuv420p -movflags +faststart $Out
Write-Output "wrote $Out"
