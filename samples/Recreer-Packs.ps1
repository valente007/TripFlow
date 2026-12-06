$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

foreach ($name in 'normandie_velo', 'thailande_famille') {
    $source = Join-Path $PSScriptRoot "sources/$name"
    $target = Join-Path $PSScriptRoot "$name.trip"
    $temporary = Join-Path $PSScriptRoot "$name.$([guid]::NewGuid()).tmp"
    try {
        $zip = [IO.Compression.ZipFile]::Open($temporary, [IO.Compression.ZipArchiveMode]::Create)
        try {
            foreach ($metadata in 'manifest.json', 'trip.json') {
                [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
                    $zip, (Join-Path $source $metadata), $metadata
                ) | Out-Null
            }
            foreach ($folder in 'images', 'routes', 'documents') {
                $directory = Join-Path $source $folder
                if (!(Test-Path -LiteralPath $directory -PathType Container)) { continue }
                foreach ($file in Get-ChildItem -LiteralPath $directory -Recurse -File) {
                    $entry = [IO.Path]::GetRelativePath($source, $file.FullName).Replace('\', '/')
                    [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $file.FullName, $entry) | Out-Null
                }
            }
        } finally {
            $zip.Dispose()
        }
        [IO.File]::Move($temporary, $target, $true)
        Get-Item -LiteralPath $target
    } finally {
        if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary }
    }
}
