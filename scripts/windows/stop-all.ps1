<#
.SYNOPSIS
  Stops all local SkillMatch processes started by scripts\windows\start-all.ps1.
#>
[CmdletBinding()]
param()

$ErrorActionPreference = 'Continue'

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$RunDir = Join-Path $RootDir '.run'

if (-not (Test-Path $RunDir)) {
    Write-Host 'No .run directory found; nothing to stop.'
    exit 0
}

$pidFiles = Get-ChildItem -Path $RunDir -Filter '*.pid' -File -ErrorAction SilentlyContinue
if (-not $pidFiles -or $pidFiles.Count -eq 0) {
    Write-Host 'No running PID files found.'
    exit 0
}

foreach ($pf in $pidFiles) {
    $name = [System.IO.Path]::GetFileNameWithoutExtension($pf.Name)
    $pidText = (Get-Content $pf.FullName -ErrorAction SilentlyContinue | Out-String).Trim()
    if ($pidText -match '^\d+$') {
        $procId = [int]$pidText
        if (Get-Process -Id $procId -ErrorAction SilentlyContinue) {
            Write-Host "[STOP] $name (PID $procId)"
            & taskkill /PID $procId /T /F 2>$null | Out-Null
        }
    }
    Remove-Item -Path $pf.FullName -Force -ErrorAction SilentlyContinue
}

Write-Host 'All SkillMatch processes stopped.'
