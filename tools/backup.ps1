[CmdletBinding()]
param(
    [string]$Label = 'change',
    [string]$ProjectRoot = '',
    [string]$BackupRoot = '',
    [switch]$IncludeDist
)

$ErrorActionPreference = 'Stop'

if ([string]::IsNullOrWhiteSpace($ProjectRoot)) {
    $ProjectRoot = Split-Path -Parent $PSScriptRoot
}
if ([string]::IsNullOrWhiteSpace($ProjectRoot)) {
    throw 'ProjectRoot could not be resolved; pass -ProjectRoot explicitly.'
}

$project = (Resolve-Path -LiteralPath $ProjectRoot).Path
if ([string]::IsNullOrWhiteSpace($BackupRoot)) {
    $BackupRoot = Join-Path (Split-Path -Parent $project) '_backups'
}
$stamp = Get-Date -Format 'yyyyMMdd_HHmmss'
$safeLabel = ($Label -replace '[^\w\-\.]+', '-').Trim('-')
if ([string]::IsNullOrWhiteSpace($safeLabel)) {
    $safeLabel = 'change'
}

New-Item -ItemType Directory -Force -Path $BackupRoot | Out-Null
$zipPath = Join-Path $BackupRoot ("VeilBrowser_{0}_{1}.zip" -f $stamp, $safeLabel)

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$excludePattern = '\\(\.gradle|build|\.idea)\\'
if (-not $IncludeDist) {
    $excludePattern = '\\(\.gradle|build|\.idea|dist)\\'
}

$files = Get-ChildItem -LiteralPath $project -Recurse -File -Force |
    Where-Object { $_.FullName -notmatch $excludePattern -and $_.Extension -ne '.log' }

$stream = [IO.File]::Open($zipPath, [IO.FileMode]::Create)
$archive = New-Object IO.Compression.ZipArchive($stream, [IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($file in $files) {
        $relative = $file.FullName.Substring($project.Length + 1).Replace('\', '/')
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
            $archive, $file.FullName, $relative,
            [IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }

    $info = @(
        'VeilBrowser source backup',
        "Time: $stamp",
        "Label: $safeLabel",
        "Project: $project",
        "Excluded: .gradle/, build/, .idea/" + $(if ($IncludeDist) { '' } else { ', dist/' }),
        ''
    ) -join "`r`n"

    $entry = $archive.CreateEntry('BACKUP_INFO.txt')
    $writer = New-Object IO.StreamWriter($entry.Open())
    $writer.Write($info)
    $writer.Dispose()
}
finally {
    $archive.Dispose()
    $stream.Dispose()
}

$item = Get-Item -LiteralPath $zipPath
Write-Host ("Backup created: {0} ({1:N2} MB)" -f $item.FullName, ($item.Length / 1MB))
