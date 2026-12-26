# Install Industry alone on a clean instance, or upgrade the two development jars together.
[CmdletBinding()]
param([string]$Instance, [string]$FixCoreJar)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$handoff = Join-Path $root '..\接续\HANDOFF.json'
if (!$Instance) {
    if (!(Test-Path -LiteralPath $handoff)) { throw 'Pass -Instance with the path of a GTNH instance.' }
    $Instance = (Get-Content -LiteralPath $handoff -Encoding UTF8 -Raw | ConvertFrom-Json).instances.B.path
}
$Instance = (Resolve-Path -LiteralPath $Instance).Path
$mods = Join-Path $Instance 'mods'
if (!(Test-Path -LiteralPath $mods -PathType Container)) { throw 'Missing mods directory' }
$version = (Get-Content -LiteralPath (Join-Path $root 'version.txt') -Raw).Trim()
if ($version -ne '0.7.0') { throw 'This installer is for the 0.7.0 migration.' }
$built = Join-Path $root "dist\E-RUL-Industry-$version.jar"
$processes = Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" -ErrorAction Stop
foreach ($p in $processes) {
    if (!$p.CommandLine -or $p.CommandLine -match 'launchwrapper|net\.minecraft\.client|lwjgl3ify|@.*launch\.args|minecraft_server') {
        throw "Close Minecraft before installing (PID $($p.ProcessId))."
    }
}
$lock = [IO.File]::Open((Join-Path $Instance '.erul-fixcore-install.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
$staged = @()
$retired = @()
$installed = @()
try {
    $cores = @(Get-ChildItem -LiteralPath $mods -File -Filter 'E-RUL-FixCore-*.jar')
    $industries = @(Get-ChildItem -LiteralPath $mods -File -Filter 'E-RUL-Industry-*.jar')
    if ($cores.Count -gt 1 -or $industries.Count -gt 1) { throw 'Multiple active builds' }
    $old = @()
    $sources = @($built)
    if ($cores.Count -and $cores[0].Name -ne 'E-RUL-FixCore-2.9.89-B.jar') {
        if ($cores[0].Name -ne 'E-RUL-FixCore-2.9.88-B.jar' -or
            (Get-FileHash -LiteralPath $cores[0].FullName).Hash -ne '66EA9925029CB1A4CCDF9A068E9980CBBCAE1E9D5AD240341888962876D61433') {
            throw 'Expected FixCore 2.9.88-B or 2.9.89-B.'
        }
        if (!$FixCoreJar) { $FixCoreJar = Join-Path $root '..\E-RUL-FixCore\dist\E-RUL-FixCore-2.9.89-B.jar' }
        $FixCoreJar = (Resolve-Path -LiteralPath $FixCoreJar).Path
        if ((Split-Path -Leaf $FixCoreJar) -ne 'E-RUL-FixCore-2.9.89-B.jar') { throw 'Expected new FixCore 2.9.89-B' }
        $sources += $FixCoreJar
        $old += $cores[0]
    }
    if ($industries.Count) {
        if ($industries[0].Name -ne 'E-RUL-Industry-0.6.2.jar' -or
            (Get-FileHash -LiteralPath $industries[0].FullName).Hash -ne 'C7B68A348B19224BE625D2A15641FF2638C5932D457F64C283430FDF6E229EDB') {
            throw 'Expected Industry 0.6.2 or a clean installation.'
        }
        $old += $industries[0]
    }
    foreach ($jar in $old) {
        if (Test-Path -LiteralPath ($jar.FullName + '.disabled')) { throw "Rollback file already exists for $($jar.Name)" }
    }
    foreach ($source in $sources) {
        $target = Join-Path $mods (Split-Path -Leaf $source)
        $hash = ((Get-Content -LiteralPath "$source.sha256" -Raw).Trim() -split '\s+',2)[0]
        if ((Get-FileHash -LiteralPath $source).Hash -ne $hash) { throw "Invalid build checksum for $source" }
        $stage = "$target.$([Guid]::NewGuid().ToString('N')).tmp"
        [IO.File]::Copy($source, $stage, $false)
        $staged += @{ File = $stage; Target = $target; Hash = $hash }
        if ((Get-FileHash -LiteralPath $stage).Hash -ne $hash) { throw 'Staging failed' }
    }
    foreach ($jar in $old) {
        [IO.File]::Move($jar.FullName, $jar.FullName + '.disabled')
        $retired += $jar.FullName
    }
    foreach ($entry in $staged) {
        [IO.File]::Move($entry.File, $entry.Target)
        $installed += $entry
        if ((Get-FileHash -LiteralPath $entry.Target).Hash -ne $entry.Hash) { throw 'Installation failed' }
        Write-Output "$($entry.Hash)  $($entry.Target)"
    }
} catch {
    foreach ($entry in $installed) { [IO.File]::Move($entry.Target, $entry.File) }
    foreach ($path in $retired) { [IO.File]::Move("$path.disabled", $path) }
    throw
} finally {
    $lock.Dispose()
    foreach ($entry in $staged) {
        if ([IO.File]::Exists($entry.File)) { [IO.File]::Delete($entry.File) }
    }
}
