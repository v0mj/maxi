# Scans a game log for Maxi / Veil / GeckoLib problems: ERROR and FATAL lines, exceptions (with their stack trace folded into one
# finding) and, unless -NoWarn, warnings that name maxi, veil, geckolib or pinwheel (shader / pipeline / material trouble).
# Known harmless noise is ignored (list below). Prints a summary; exit code 0 = clean, 1 = findings, 2 = no such log.
#
#   tools\logscan.ps1                           run\logs\latest.log (works while the game is running: the file is opened shared)
#   tools\logscan.ps1 -Log run-gametest\logs\latest.log
#   tools\logscan.ps1 -NoWarn -Max 10           errors and exceptions only, show at most 10 findings
#
# Reads only; never touches the game or the log.
param([string]$Log = "", [switch]$NoWarn, [int]$Max = 40)
$root = Split-Path $PSScriptRoot -Parent
if (-not $Log) { $Log = Join-Path $root "run\logs\latest.log" }
elseif (-not [IO.Path]::IsPathRooted($Log)) { $Log = Join-Path $root $Log }
if (-not (Test-Path $Log)) { Write-Host "logscan: no log at $Log"; exit 2 }

# harmless: vanilla complains about our boss entities having no data fixer; Iris / Quilt / server-translations classes are simply
# not installed (their mixins are optional); dev-environment loader notes; vanilla sound gaps; owo's client mixins on a server.
$ignore = @(
	'No data fixer registered for',
	'(?i)iris', '(?i)quilt', 'SystemDelegatedLanguage', 'nucleoid',
	'geckolib\.refmap\.json',
	'Class path entries reference missing files',
	'getRootPath access for',
	'Missing sound for event: minecraft:',
	'Cannot load class .* in environment type'
)
$ignoreRx = [regex]($ignore -join '|')
$header = [regex]'^\[\d\d:\d\d:\d\d\] \[[^\]]*/(?<lvl>[A-Z]+)\]'
$exc = [regex]'\b(?:[a-z_]\w*\.)+[A-Z]\w*(?:Exception|Error)\b'
$ours = [regex]'(?i)maxi|veil|geckolib|pinwheel'
$trace = [regex]'^\s+at |^\s*Caused by:|^\s+\.\.\. \d+ more'

$findings = New-Object System.Collections.Generic.List[object]
$cur = $null
function Close-Finding { if ($script:cur) { $script:findings.Add($script:cur); $script:cur = $null } }

$fs = [IO.File]::Open($Log, 'Open', 'Read', 'ReadWrite')
$rd = New-Object IO.StreamReader($fs)
$n = 0
try {
	while (($line = $rd.ReadLine()) -ne $null) {
		$n++
		if ($trace.IsMatch($line)) {
			if ($cur) { $cur.Trace++; if ($line -match 'Caused by:' -and -not $cur.Cause) { $cur.Cause = $line.Trim() } }
			continue
		}
		Close-Finding
		if ($ignoreRx.IsMatch($line)) { continue }
		$m = $header.Match($line)
		$lvl = if ($m.Success) { $m.Groups['lvl'].Value } else { '' }
		$kind = $null
		if ($lvl -eq 'ERROR' -or $lvl -eq 'FATAL') { $kind = 'error' }
		elseif ($exc.IsMatch($line)) { $kind = 'exception' }
		elseif (-not $NoWarn -and $lvl -eq 'WARN' -and $ours.IsMatch($line)) { $kind = 'warning' }
		if ($kind) { $cur = [pscustomobject]@{ Kind = $kind; Line = $n; Text = $line.Trim(); Trace = 0; Cause = '' } }
	}
	Close-Finding
} finally { $rd.Dispose(); $fs.Dispose() }

$count = @{ error = 0; exception = 0; warning = 0 }
foreach ($f in $findings) { $count[$f.Kind]++ }
Write-Host "logscan: $Log  ($n lines)"
Write-Host ("  errors {0}   exceptions {1}   warnings {2}" -f $count.error, $count.exception, $count.warning)
$shown = 0
foreach ($f in $findings) {
	if ($shown++ -ge $Max) { Write-Host "  ... and $($findings.Count - $Max) more"; break }
	$t = if ($f.Text.Length -gt 200) { $f.Text.Substring(0, 200) + '...' } else { $f.Text }
	Write-Host ("  [{0}] line {1}: {2}" -f $f.Kind, $f.Line, $t)
	if ($f.Trace -gt 0) { Write-Host ("      ({0} stack lines){1}" -f $f.Trace, $(if ($f.Cause) { ' ' + $f.Cause } else { '' })) }
}
if ($findings.Count -gt 0) { Write-Host "logscan: FINDINGS"; exit 1 }
Write-Host "logscan: clean"
exit 0
