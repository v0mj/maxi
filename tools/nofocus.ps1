# Window helpers that never take focus away from the user (they work in other apps while the game runs on the main screen).
#   . "$PSScriptRoot\nofocus.ps1"
#   Show-NoFocus $proc   -> un-minimizes the game window WITHOUT activating it (gdigrab cannot capture a minimized window)
#   Get-Foreground / Set-Foreground $h  -> remember and give back the user's focused window
Add-Type @"
using System; using System.Runtime.InteropServices;
public class MaxiWin {
 [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr h);
 [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c);
 [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
 [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
}
"@ -ErrorAction SilentlyContinue
function Show-NoFocus($proc) { if ([MaxiWin]::IsIconic($proc.MainWindowHandle)) { [MaxiWin]::ShowWindow($proc.MainWindowHandle, 4) | Out-Null; Start-Sleep -Milliseconds 400 } }  # 4 = SW_SHOWNOACTIVATE
function Get-Foreground { [MaxiWin]::GetForegroundWindow() }
function Set-Foreground([IntPtr]$h) { if ($h -ne [IntPtr]::Zero) { [MaxiWin]::SetForegroundWindow($h) | Out-Null } }
