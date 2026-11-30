# Copies the current release into the OneDrive share folder, for people without a GitHub account.
# The folder is shared once by link ("anyone with the link can view"); new versions simply appear in it.
#   OneDrive\Maxi\maxi-<ver>.jar          the mod (server + clients)
#   OneDrive\Maxi\maxi-source-<ver>.zip   the source code at that version (git archive of HEAD)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root
$ver = ((Get-Content gradle.properties) -match '^mod_version=')[0].Split('=')[1].Trim()
$jar = "releases\maxi-$ver.jar"
if (-not (Test-Path $jar)) { throw "$jar fehlt - erst bauen und nach releases/ kopieren" }
if (git status --porcelain) { Write-Warning "Uncommittete Aenderungen sind NICHT im Quellcode-ZIP (es zeigt den letzten Commit)." }
$dest = Join-Path $env:OneDrive 'Maxi'
New-Item -ItemType Directory -Force $dest | Out-Null
Copy-Item $jar $dest -Force
git archive --format=zip -o (Join-Path $dest "maxi-source-$ver.zip") HEAD
# keep only the newest three versions of each, so the shared folder stays tidy
foreach ($pat in 'maxi-[0-9]*.jar', 'maxi-source-*.zip') {
	Get-ChildItem $dest -Filter $pat | Sort-Object LastWriteTime -Descending | Select-Object -Skip 3 | Remove-Item
}
# make sure OneDrive is running so the files upload
if (-not (Get-Process OneDrive -ErrorAction SilentlyContinue)) {
	$exe = @("$env:ProgramFiles\Microsoft OneDrive\OneDrive.exe", "$env:LOCALAPPDATA\Microsoft\OneDrive\OneDrive.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
	if ($exe) { Start-Process $exe -ArgumentList '/background' }
}
Write-Output "Geteilt: $dest (maxi-$ver.jar, maxi-source-$ver.zip)"
