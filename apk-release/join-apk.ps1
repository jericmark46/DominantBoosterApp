param(
    [string]$Output = "DominantBoosterApp-1.7.apk"
)

$ErrorActionPreference = "Stop"

$parts = Get-ChildItem -Path $PSScriptRoot -Filter "DominantBoosterApp-1.7.apk.part*" |
    Sort-Object Name

if (-not $parts) {
    throw "No .part files found next to this script."
}

$outPath = Join-Path $PSScriptRoot $Output

if (Test-Path -LiteralPath $outPath) {
    Remove-Item -LiteralPath $outPath
}

$outStream = [System.IO.File]::Create($outPath)

try {
    foreach ($part in $parts) {
        $inStream = [System.IO.File]::OpenRead($part.FullName)
        try {
            $inStream.CopyTo($outStream)
        }
        finally {
            $inStream.Dispose()
        }
        Write-Host ("Joined {0}" -f $part.Name)
    }
}
finally {
    $outStream.Dispose()
}

Write-Host ""
Write-Host ("Joined {0} part(s) into: {1}" -f $parts.Count, $outPath)
Write-Host "SHA256 (expected 89d9475116de26b3f0958e908f6833b7cb859ad894c79d952a8bc8a1c4c734cb):"
(Get-FileHash -LiteralPath $outPath -Algorithm SHA256).Hash.ToLower()
