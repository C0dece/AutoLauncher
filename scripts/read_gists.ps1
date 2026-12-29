param(
    [int]$Limit = 5,
    [string]$GistId = ""
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    throw "gh CLI is not installed or not in PATH."
}

if ($GistId) {
    gh gist view $GistId
    exit 0
}

Write-Host "=== Recent AutoLauncher Gists ===" -ForegroundColor Cyan
$lines = gh gist list --limit 30 | Where-Object { $_ -match "AutoLauncher" } | Select-Object -First $Limit
if (-not $lines) {
    Write-Host "No AutoLauncher gists found yet." -ForegroundColor Yellow
    exit 0
}
$lines | ForEach-Object { Write-Host $_ }
Write-Host "`nView a specific gist: .\scripts\read_gists.ps1 -GistId <ID>" -ForegroundColor DarkGray
