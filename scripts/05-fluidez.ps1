# PASSO 5 (opcional): segunda rodada de fluidez.
# Sem parametros so MOSTRA (nao altera nada): quem esta usando RAM, RAM e armazenamento livres, e o que faria.
# Com -Aplicar:
#  - congela mais alguns itens de fundo/fabrica (SOMENTE 'pm disable-user --user 0', volta com .\restore.ps1)
#  - desliga a "busca de Wi-Fi sempre ativa" (varredura de redes em segundo plano; o Wi-Fi continua normal)
#  - limpa caches de apps (cada app recria o seu; nada de login ou dado e apagado)
#  - roda a manutencao de armazenamento do Android (fstrim), que deixa a memoria interna mais rapida
# Nunca toca em Cast, Bluetooth, audio, Ambilight, voz/Assistente, teclado, Play Store/Services, HDMI ou Wi-Fi.
#
# Uso: .\scripts\05-fluidez.ps1             (so ver)
#      .\scripts\05-fluidez.ps1 -Aplicar    (aplica depois de digitar CONGELAR)
param([string]$Tv, [switch]$Aplicar)
. "$PSScriptRoot\common.ps1"

$dirs = @(Get-BackupDirs)
if ($dirs.Count -eq 0) { throw 'Rode .\scripts\01-backup.ps1 primeiro.' }
$frozenLog = Join-Path $dirs[-1].FullName 'frozen.txt'

$extra = [ordered]@{
    'tv.pluto.android'                                     = 'Pluto TV (anuncios, servico de canais)'
    'com.google.android.videos'                            = 'Google TV / Play Filmes'
    'org.droidtv.android.fitness'                          = 'Philips Fitness'
    'com.mediatek.android.leanbacklauncher.partnercustomizer' = 'Personalizacao do launcher de fabrica (ja congelado)'
    'com.google.android.onetimeinitializer'                = 'Inicializador de primeira configuracao (ja usado)'
    'com.android.dreams.basic'                             = 'Protetor de tela "Cores" (o Lumen tem o Aerial)'
    'com.android.printspooler'                             = 'Servico de impressao (inutil na TV)'
}
$settings = [ordered]@{ 'wifi_scan_always_enabled' = '0' }

Connect-Tv $Tv
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$diag = Join-Path $Script:Backups "fluidez-$stamp.txt"

function Show-Status([string]$label) {
    $m = Invoke-Tv cat /proc/meminfo
    $tot = ($m | Select-String '^MemTotal:\s+(\d+)').Matches.Groups[1].Value
    $av = ($m | Select-String '^MemAvailable:\s+(\d+)').Matches.Groups[1].Value
    if ($tot -and $av) {
        Write-Host ("RAM livre {0}: {1} MB de {2} MB" -f $label, [int]([int64]$av / 1024), [int]([int64]$tot / 1024)) -ForegroundColor Cyan
    }
    $df = Invoke-Tv df -h /data | Select-Object -Last 1
    Write-Host ("Armazenamento interno {0}: {1}" -f $label, ("$df" -replace '\s+', ' ')) -ForegroundColor Cyan
}

# Diagnostico (so leitura) salvo em backups\fluidez-<data>.txt
$mem = @(Invoke-Tv dumpsys meminfo)
"=== dumpsys meminfo ===" | Out-File $diag -Encoding utf8
$mem | Out-File $diag -Append -Encoding utf8
"=== pacotes ativos ===" | Out-File $diag -Append -Encoding utf8
Get-TvPackages '-e' | Sort-Object | Out-File $diag -Append -Encoding utf8
"=== pacotes desativados ===" | Out-File $diag -Append -Encoding utf8
Get-TvPackages '-d' | Sort-Object | Out-File $diag -Append -Encoding utf8
"=== animacoes / wifi scan ===" | Out-File $diag -Append -Encoding utf8
foreach ($k in @('window_animation_scale', 'transition_animation_scale', 'animator_duration_scale', 'wifi_scan_always_enabled')) {
    "$k=" + ("" + (Invoke-Tv settings get global $k)).Trim() | Out-File $diag -Append -Encoding utf8
}

Write-Host ''
Show-Status 'agora'
Write-Host ''
Write-Host 'Quem mais usa RAM agora:' -ForegroundColor Yellow
$i = [array]::IndexOf($mem, ($mem | Where-Object { $_ -match 'Total PSS by process' } | Select-Object -First 1))
if ($i -ge 0) {
    $mem[($i + 1)..($i + 15)] | Where-Object { $_ -match 'K:' } | ForEach-Object { Write-Host ("  " + $_.Trim()) }
}

$enabled = @(Get-TvPackages '-e')
$list = [ordered]@{}
foreach ($k in $extra.Keys) { if ($enabled -contains $k) { $list[$k] = $extra[$k] } }

Write-Host ''
if ($list.Count -gt 0) {
    Write-Host 'Vai congelar (pm disable-user --user 0, reversivel com .\restore.ps1):' -ForegroundColor Yellow
    foreach ($k in $list.Keys) { Write-Host ("  {0,-56} {1}" -f $k, $list[$k]) }
} else { Write-Host 'Nenhum pacote novo para congelar.' -ForegroundColor Green }
Write-Host 'Ajustes:' -ForegroundColor Yellow
foreach ($k in $settings.Keys) {
    $cur = ("" + (Invoke-Tv settings get global $k)).Trim()
    Write-Host ("  {0,-30} {1} -> {2}" -f $k, $cur, $settings[$k])
}
Write-Host '  limpar caches de apps + manutencao do armazenamento (fstrim)'
Write-Host ''
Write-Host "Diagnostico completo salvo em: $diag" -ForegroundColor Green

if (-not $Aplicar) { Write-Host 'Nada foi alterado. Para aplicar: .\scripts\05-fluidez.ps1 -Aplicar'; return }

$go = Read-Host 'Digite CONGELAR para aplicar (qualquer outra coisa cancela)'
if ($go -ne 'CONGELAR') { Write-Host 'Cancelado. Nada foi alterado.'; return }

foreach ($k in $list.Keys) {
    $res = Invoke-Tv pm disable-user --user 0 $k
    Write-Host "  $res"
    if ("$res" -match 'disabled') { Add-Content -Path $frozenLog -Value $k -Encoding ascii }
}
foreach ($k in $settings.Keys) { Invoke-Tv settings put global $k $settings[$k] | Out-Null }

Write-Host 'Limpando caches de apps...'
Invoke-Tv pm trim-caches 999G | Out-Null
Write-Host 'Manutencao do armazenamento (pode levar 1-2 min)...'
Invoke-Tv sm idle-maint run | Out-Null
Invoke-Tv am kill-all | Out-Null
Start-Sleep -Seconds 3

Write-Host ''
Show-Status 'depois'
Write-Host ''
Write-Host "Registro do que foi congelado: $frozenLog" -ForegroundColor Green
Write-Host 'Para desfazer tudo: .\restore.ps1'
$rb = Read-Host 'Reiniciar a TV agora (recomendado)? [S/n]'
if (-not $rb -or $rb -match '^[sS]') { Invoke-Tv reboot | Out-Null; Write-Host 'A TV vai apagar e voltar em ~1 minuto.' }
