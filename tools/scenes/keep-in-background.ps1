# Keeps the windows of the test games off-screen, at the bottom of the Z-order and never active.
# Only games started from this repository: the game somebody is playing meanwhile is never touched.
# Runs until -Seconds elapse. Logs to stdout.
param([int]$Seconds = 900)
Add-Type @"
using System;
using System.Runtime.InteropServices;
public static class W {
  [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int cx, int cy, uint flags);
  [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
  [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll")] public static extern int GetWindowLong(IntPtr h, int i);
  [DllImport("user32.dll")] public static extern int SetWindowLong(IntPtr h, int i, int v);
  [DllImport("user32.dll")] public static extern void keybd_event(byte vk, byte scan, uint flags, UIntPtr extra);
  public static void GiveBack(IntPtr target) {
    // Windows only lets the foreground owner hand focus over; a synthetic ALT tap lifts that restriction.
    keybd_event(0x12, 0, 0, UIntPtr.Zero); keybd_event(0x12, 0, 2, UIntPtr.Zero);
    SetForegroundWindow(target);
  }
  public struct RECT { public int L, T, R, B; }
}
"@
$SWP_NOSIZE = 0x0001; $SWP_NOACTIVATE = 0x0010
$HWND_BOTTOM = [IntPtr]1
$userWindow = [W]::GetForegroundWindow()
$deadline = (Get-Date).AddSeconds($Seconds)
$seen = @{}
$repo = (Resolve-Path "$PSScriptRoot/../..").Path
$ours = @{}
function Test-Ours($p) {
  $key = "$($p.Id) $($p.StartTime.Ticks)"
  if (-not $ours.ContainsKey($key)) {
    $line = [string](Get-CimInstance Win32_Process -Filter "ProcessId=$($p.Id)").CommandLine
    $ours[$key] = $line.Replace('/', '\').IndexOf($repo, [StringComparison]::OrdinalIgnoreCase) -ge 0
  }
  $ours[$key]
}
while ((Get-Date) -lt $deadline) {
  foreach ($p in Get-Process -Name java, javaw -ErrorAction SilentlyContinue) {
    $h = $p.MainWindowHandle
    if ($h -eq [IntPtr]::Zero -or $p.MainWindowTitle -notmatch 'Minecraft') { continue }
    if (-not (Test-Ours $p)) { continue }
    $r = New-Object W+RECT
    [void][W]::GetWindowRect($h, [ref]$r)
    $ex = [W]::GetWindowLong($h, -20)
    if (($ex -band 0x08000000) -eq 0) { [void][W]::SetWindowLong($h, -20, $ex -bor 0x08000000) }  # WS_EX_NOACTIVATE
    if ($r.L -gt -2500) {
      [void][W]::SetWindowPos($h, $HWND_BOTTOM, -4000, 40, 0, 0, $SWP_NOSIZE -bor $SWP_NOACTIVATE)
      if (-not $seen.ContainsKey($h)) { Write-Output "$(Get-Date -f HH:mm:ss) moved off-screen: '$($p.MainWindowTitle)' pid $($p.Id)"; $seen[$h] = 1 }
    }
    $fg = [W]::GetForegroundWindow()
    if ($fg -eq $h -and $userWindow -ne [IntPtr]::Zero) {
      [W]::GiveBack($userWindow)
      Write-Output "$(Get-Date -f HH:mm:ss) focus given back to previous window"
    }
  }
  Start-Sleep -Milliseconds 50
}
Write-Output "watcher finished"
