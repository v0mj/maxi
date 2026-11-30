# Grabs one still frame of the running dev client, optionally after sending dev commands.
# Usage: tools\snap.ps1 -Out shot.png [-Commands "reload","/maxi demo show pose_x"] [-Wait 1500]
param([string]$Out = "shot.png", [string[]]$Commands = @(), [int]$Wait = 1200)
$root = Split-Path $PSScriptRoot -Parent
$proc = Get-Process javaw, java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Select-Object -First 1
if (-not $proc) { Write-Error "Minecraft window not found"; exit 1 }
Add-Type @"
using System; using System.Runtime.InteropServices;
public class W2 { [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h); }
"@
[W2]::SetForegroundWindow($proc.MainWindowHandle) | Out-Null
if ($Commands.Count -gt 0) { Set-Content -Path (Join-Path $root "run\maxi_dev.txt") -Value $Commands }
Start-Sleep -Milliseconds $Wait
ffmpeg -y -loglevel error -f gdigrab -i "title=$($proc.MainWindowTitle)" -frames:v 1 $Out
Write-Output "wrote $Out"
