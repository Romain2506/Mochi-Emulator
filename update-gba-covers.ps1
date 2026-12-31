# Generate a small offline index from public metadata only. Never fetch game binaries.
$ErrorActionPreference='Stop'
$dat=(Invoke-WebRequest -TimeoutSec 30 'https://raw.githubusercontent.com/libretro/libretro-database/master/metadat/no-intro/Nintendo%20-%20Game%20Boy%20Advance.dat').Content
if ($dat -is [byte[]]) { $dat=[Text.Encoding]::UTF8.GetString($dat) }
$html=(Invoke-WebRequest -TimeoutSec 30 'https://thumbnails.libretro.com/Nintendo%20-%20Game%20Boy%20Advance/Named_Boxarts/').Content
$paths=@{}
foreach ($m in [regex]::Matches($html,'href="([^"/?#\\]+)\.png"')) {
    $file=$m.Groups[1].Value
    $paths[[uri]::UnescapeDataString($file)]=$file
}
$entries=@{}
foreach ($block in ($dat -split '(?m)^game \(')) {
    $title=[regex]::Match($block,'(?m)^\s*name "([^"]+)"').Groups[1].Value
    $code=[regex]::Match($block,'(?m)^\s*serial "([A-Z0-9]{4})"').Groups[1].Value
    if ($code -and $paths.ContainsKey($title) -and $title -notmatch '\((Proto|Beta|Demo|Sample)') {
        $base=$title -replace ' \(Rev \d+\)',''
        if (!$entries.ContainsKey($code)) { $entries[$code]=@{} }
        $entries[$code][$base]=if ($paths.ContainsKey($base)) { $paths[$base] } else { $paths[$title] }
    }
}
$rows=foreach ($code in ($entries.Keys | Sort-Object)) {
    if ($entries[$code].Count -eq 1) { "$code $($entries[$code].Values | Select-Object -First 1)" }
}
if ($rows.Count -lt 1000 -or !($rows -match '^BPEF Pokemon%20-%20Version%20Emeraude')) { throw "Unexpected metadata ($($rows.Count))" }
[void][IO.Directory]::CreateDirectory("$PSScriptRoot/app/src/main/assets")
$rows | Set-Content "$PSScriptRoot/app/src/main/assets/gba-covers.txt" -Encoding utf8NoBOM
$rows.Count
