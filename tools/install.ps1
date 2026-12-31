# Upgrade Industry independently. Never change FixCore.
[CmdletBinding()]
param([string]$Instance, [string]$DispatchRecipe)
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
if ($version -ne '0.29.0') { throw 'This installer is for Industry 0.29.0.' }
$expectedBuild = 'A8EB7FF741ED23DBB02D2E21202179F028D8E26A8E06BF0F61B45BA944837504'
if ($expectedBuild -cnotmatch '^[0-9A-F]{64}$') { throw 'Industry 0.29.0 is waiting for isolated validation.' }
$built = Join-Path $root "dist\E-RUL-Industry-$version.jar"
# GT keeps existing non-English properties. Match both the key and an exact shipped value.
function Update-IndustryTips([string]$Text, $Rules) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try {
        $pattern = '(?m)^([ \t]*S:gt\.blockmachines\.erulindustry\.([a-z_]+\.(?:tooltip(?:_secondary)?|name))=)([^\r\n]*)'
        return [regex]::Replace($Text, $pattern, [Text.RegularExpressions.MatchEvaluator]{
            param($entry)
            $key = $entry.Groups[2].Value
            $property = $Rules.PSObject.Properties[$key]
            if (!$property) { return $entry.Value }
            $value = [Text.Encoding]::UTF8.GetBytes($entry.Groups[3].Value)
            $hash = [BitConverter]::ToString($sha.ComputeHash($value)).Replace('-', '')
            if ($property.Value.previous -ccontains $hash) {
                return $entry.Groups[1].Value + $property.Value.current
            }
            return $entry.Value
        })
    } finally { $sha.Dispose() }
}
function Assert-MinecraftClosed {
    $processes = Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" -ErrorAction Stop
    foreach ($p in $processes) {
        if (!$p.CommandLine -or $p.CommandLine -match 'launchwrapper|net\.minecraft\.client|lwjgl3ify|@.*launch\.args|minecraft_server') {
            throw "Close Minecraft before installing (PID $($p.ProcessId))."
        }
    }
}
Assert-MinecraftClosed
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
    if ($cores.Count -ne 1 -or $cores[0].Name -ne 'E-RUL-FixCore-2.9.89-B.jar' -or
        (Get-FileHash -LiteralPath $cores[0].FullName).Hash -ne 'C8A347D595BAEEBD92B24657CB773E370129733C8CE41E2224B6B3B58CBF631E') {
        throw 'Expected unchanged FixCore 2.9.89-B.'
    }
    if ($industries.Count -and $industries[0].Name -ceq "E-RUL-Industry-$version.jar" -and
        (Get-FileHash -LiteralPath $industries[0].FullName).Hash -eq $expectedBuild) {
        $sources = @()
    } elseif ($industries.Count) {
        $previous = @{
            'E-RUL-Industry-0.28.0.jar' = '9916BED68E6FED0979076316730D0E274EF95C1AC429404653AFC019BE204E10'
            'E-RUL-Industry-0.27.0.jar' = '2024025042173F523049E5A6446F14AE230B2FB8B13479DEA04650F51A121930'
            'E-RUL-Industry-0.26.0.jar' = '7629300AC51A01BAE3C8A814B762FAB3FA7D7E0696038B8A0BB474D5F0205209'
            'E-RUL-Industry-0.25.0.jar' = 'FBAC2F828F7A978BDD2746C9F565CEECF936053191BA3F7327A8C39EC85A1DBA'
            'E-RUL-Industry-0.24.0.jar' = 'FABDC827E9986C8A0E3467141B2E4B71C70DBDCE794D1467C36E242B4A80AA3E'
            'E-RUL-Industry-0.23.0.jar' = 'AE090C49F03B7AFC5CB2AF1DC57F37A3002F17C8ED45A6311AA80A37A1493FE6'
            'E-RUL-Industry-0.22.0.jar' = '1310135EA600FD3141CF6830D2C32344C81A31542C52E1E5CE7B06262CBA2568'
            'E-RUL-Industry-0.21.0.jar' = 'D58A5941B0D594D5C3678C6124A45A5FA91E654470FE6EFE8A5865C04890225F'
            'E-RUL-Industry-0.20.0.jar' = '50DDE784BE2565174965172FADC89FBEC9B02FE1B1BD8F3A75A2DECD8839F77E'
            'E-RUL-Industry-0.19.1.jar' = '11679564E391BB270A94E11275AA942F66629FCE4819195734676BB7E2F2A768'
            'E-RUL-Industry-0.19.0.jar' = '80D682CCC402D740B938E4206F0A272D3A0DA0173D54024D4405BCD6270397E2'
            'E-RUL-Industry-0.18.0.jar' = 'DDCE0ED34D441193D6E10F5D33E1377749349AFD9E152CC47AE674C0DB0EF05B'
            'E-RUL-Industry-0.17.0.jar' = 'B2C98F9D114AD0A56127771506D4D7A5B2E2F84E277C2C452CDDBB900EEDF2F1'
            'E-RUL-Industry-0.16.0.jar' = 'EB374273EE608166C4BC9C67DAD4B4FE41FB3D33106E6A88289F4D3470D4E6BE'
            'E-RUL-Industry-0.15.2.jar' = '90C793549C605AA6A9DE1AB062927FF14E3CBAE7B4A68AC038CC342C24D661A5'
            'E-RUL-Industry-0.15.1.jar' = 'A2291824A8601BED67F26E1176271491F1242D2DC7BB0FBDE5C1767F3998B113'
            'E-RUL-Industry-0.15.0.jar' = 'A361F3BFF98B093846EBFC0C9776AD9246BC68621698CE208CCD55A92A38133A'
            'E-RUL-Industry-0.14.1.jar' = '1110FB7499F2527126CAEDD1E1B752D7941FD66E2EA7E400FF8744E7268FF45A'
            'E-RUL-Industry-0.14.0.jar' = 'FD58C5DE45CA61BFC5C3F483477953D0E1632D49618604CEE0DF745210C07081'
            'E-RUL-Industry-0.12.0.jar' = 'AFD8F3E29B822C0695C375C7665483EB9391E456F182436840CACD3AB45F4208'
            'E-RUL-Industry-0.11.0.jar' = '8D4398F65F68E7DBC0098A364ADB788499C84A8DBDEAF54B0D719566D6907521'
            'E-RUL-Industry-0.10.1.jar' = 'A0CCDC262F77D1C54E3B2F0398F28011D66048D537CFBA44612974CDC551C410'
            'E-RUL-Industry-0.8.1.jar' = '0F7B8199DAAC3F5AEB702B096643E2BF9255E62C60DFFE4EE29872E4DE2D816C'
            'E-RUL-Industry-0.8.0.jar' = 'A5F36FB48481A5FEDE0BA5217E4A872F69CDB3907E1166332C9972C9C518F61A'
            'E-RUL-Industry-0.7.2.jar' = '35B726217A00B2C34E4AE4E5E0C3D73824DE36570938481320E9F0200670EE50'
            'E-RUL-Industry-0.7.1.jar' = 'F3EB84588420D212B4AB9AEDD385D461805DB2CF54706E57450330E9A85BAD7F'
            'E-RUL-Industry-0.7.0.jar' = '0A32AF4756E0F4E0C301CD2165AEC6898CCC6FEEBD05BA74E78303F5917532BA'
            'E-RUL-Industry-0.6.2.jar' = 'C7B68A348B19224BE625D2A15641FF2638C5932D457F64C283430FDF6E229EDB'
        }
        if (!$previous.ContainsKey($industries[0].Name) -or
            (Get-FileHash -LiteralPath $industries[0].FullName).Hash -ne $previous[$industries[0].Name]) {
            throw 'Expected an allowlisted Industry build through 0.28.0 or a clean installation.'
        }
        $old += $industries[0]
    }
    foreach ($jar in $old) {
        if (Test-Path -LiteralPath ($jar.FullName + '.disabled')) { throw "Rollback file already exists for $($jar.Name)" }
    }
    foreach ($source in $sources) {
        $target = Join-Path $mods (Split-Path -Leaf $source)
        $hash = ((Get-Content -LiteralPath "$source.sha256" -Raw).Trim() -split '\s+',2)[0]
        if ($hash -ne $expectedBuild -or (Get-FileHash -LiteralPath $source).Hash -ne $hash) {
            throw "Invalid build checksum for $source"
        }
        $stage = "$target.$([Guid]::NewGuid().ToString('N')).tmp"
        [IO.File]::Copy($source, $stage, $false)
        $staged += @{ File = $stage; Target = $target; Hash = $hash }
        if ((Get-FileHash -LiteralPath $stage).Hash -ne $hash) { throw 'Staging failed' }
    }
    # Stage the isolated, verified single-output upgrade in the same rollback transaction.
    $config = Join-Path $Instance 'config\erul-recipe-overrides.dat'
    if ((Test-Path -LiteralPath $config) -and
        (Get-FileHash -LiteralPath $config).Hash -eq '1298918C8C4AAA084503E987801565B06CEB0909057BC476AFE578F84342365E') {
        if (!$DispatchRecipe) { throw 'This B instance needs the verified -DispatchRecipe output migration.' }
        $source = (Resolve-Path -LiteralPath $DispatchRecipe).Path
        $hash = '1B8DD597E6D97160687762769B59602C66F6693D5FCC6643C21EB29C8B2A6728'
        if ((Get-FileHash -LiteralPath $source).Hash -ne $hash) { throw 'Unexpected recipe migration' }
        if (Test-Path -LiteralPath "$config.disabled") { throw 'Recipe rollback already exists' }
        $stage = "$config.$([Guid]::NewGuid().ToString('N')).tmp"
        [IO.File]::Copy($source, $stage, $false)
        $staged += @{ File = $stage; Target = $config; Hash = $hash }
        if ((Get-FileHash -LiteralPath $stage).Hash -ne $hash) { throw 'Recipe copy failed' }
        $old += Get-Item -LiteralPath $config
    } elseif ($DispatchRecipe) {
        throw 'Recipe config changed since QA, recheck the current copy.'
    }
    $lang = Join-Path $Instance 'GregTech_zh_CN.lang'
    if (Test-Path -LiteralPath $lang -PathType Leaf) {
        $rules = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'tips-zh_CN.json') -Encoding UTF8 -Raw | ConvertFrom-Json
        # Round-trip the BOM as a character and leave all existing line endings intact.
        $utf8 = New-Object Text.UTF8Encoding($false, $true)
        $original = $utf8.GetString([IO.File]::ReadAllBytes($lang))
        $updated = Update-IndustryTips $original $rules
        if (![string]::Equals($original, $updated, [StringComparison]::Ordinal)) {
            if (Test-Path -LiteralPath "$lang.0.28.0.disabled") { throw 'Language rollback already exists' }
            $stage = "$lang.$([Guid]::NewGuid().ToString('N')).tmp"
            $entry = @{ File = $stage; Target = $lang }
            $staged += $entry
            [IO.File]::WriteAllBytes($stage, $utf8.GetBytes($updated))
            $entry.Hash = (Get-FileHash -LiteralPath $stage).Hash
            $old += Get-Item -LiteralPath $lang
        }
    }
    Assert-MinecraftClosed
    if ($original -and ![string]::Equals($original, $utf8.GetString([IO.File]::ReadAllBytes($lang)), [StringComparison]::Ordinal)) {
        throw 'Language file changed during staging'
    }
    foreach ($jar in $old) {
        $backup = if ($jar.FullName -eq $lang) { "$lang.0.28.0.disabled" } else { $jar.FullName + '.disabled' }
        [IO.File]::Move($jar.FullName, $backup)
        $retired += @{ Original = $jar.FullName; Backup = $backup }
    }
    foreach ($entry in $staged) {
        [IO.File]::Move($entry.File, $entry.Target)
        $installed += $entry
        if ((Get-FileHash -LiteralPath $entry.Target).Hash -ne $entry.Hash) { throw 'Installation failed' }
        Write-Output "$($entry.Hash)  $($entry.Target)"
    }
} catch {
    foreach ($entry in $installed) { [IO.File]::Move($entry.Target, $entry.File) }
    foreach ($path in $retired) { [IO.File]::Move($path.Backup, $path.Original) }
    throw
} finally {
    $lock.Dispose()
    foreach ($entry in $staged) {
        if ([IO.File]::Exists($entry.File)) { [IO.File]::Delete($entry.File) }
    }
}
