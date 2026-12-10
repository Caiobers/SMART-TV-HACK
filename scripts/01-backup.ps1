# PASSO 1 (obrigatorio): backup completo da lista de pacotes antes de qualquer alteracao.
# Uso: .\scripts\01-backup.ps1 -Tv 192.168.0.50
param([string]$Tv)
. "$PSScriptRoot\common.ps1"
Connect-Tv $Tv

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$dir = Join-Path $Backups $stamp
New-Item -ItemType Directory -Force $dir | Out-Null

function Save-Output([string]$Name, [string[]]$Cmd) {
    $lines = Invoke-Tv @Cmd
    $lines | Set-Content -Path (Join-Path $dir $Name) -Encoding utf8
    return $lines
}

Write-Host 'Salvando listas de pacotes...'
$all = Save-Output 'packages-all-with-paths.txt' @('pm', 'list', 'packages', '-f')
Save-Output 'packages-enabled.txt' @('pm', 'list', 'packages', '-e') | Out-Null
Save-Output 'packages-disabled.txt' @('pm', 'list', 'packages', '-d') | Out-Null
Save-Output 'packages-system.txt' @('pm', 'list', 'packages', '-s') | Out-Null
Save-Output 'packages-thirdparty.txt' @('pm', 'list', 'packages', '-3') | Out-Null
Save-Output 'device-props.txt' @('getprop') | Out-Null
Save-Output 'settings-global.txt' @('settings', 'list', 'global') | Out-Null
Save-Output 'settings-secure.txt' @('settings', 'list', 'secure') | Out-Null

$homeAct = Get-HomeActivity
Set-Content -Path (Join-Path $dir 'home-activity.txt') -Value $homeAct -Encoding ascii

$count = @($all).Count
if ($count -lt 10) { throw "Backup suspeito: so $count pacotes listados. Nada foi alterado." }

$model = (Invoke-Tv getprop ro.product.model) -join ''
$sdkv = (Invoke-Tv getprop ro.build.version.sdk) -join ''
Write-Host ''
Write-Host "Backup salvo em: $dir" -ForegroundColor Green
Write-Host "  TV: $model (API $sdkv), $count pacotes"
Write-Host "  Launcher atual (Home): $homeAct"
Write-Host ''
Write-Host 'Para desfazer qualquer alteracao futura:  .\restore.ps1'
Write-Host 'Proximo passo:                            .\scripts\02-install.ps1'
