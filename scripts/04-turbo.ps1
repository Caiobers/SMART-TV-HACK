# PASSO 4 (opcional): deixa a TV mais leve e fluida.
#  - Congela servicos de fundo inuteis (recomendacoes, anuncios, telemetria Philips, apps de fabrica)
#    SOMENTE com 'pm disable-user --user 0' (100% reversivel com .\restore.ps1).
#  - Acelera as animacoes do sistema (janelas/transicoes 0.5x). O restore.ps1 devolve os valores do backup.
# Lista revisada contra backups\20261210-143534\packages-enabled.txt (Philips 2020/2021, Android 11, MediaTek).
# Nunca toca em Cast, Bluetooth, audio, Ambilight, voz/Assistente, teclado, Play Store/Play Services,
# entradas HDMI/TV, Wi-Fi ou atualizacao da TV.
#
# Uso: .\scripts\04-turbo.ps1 -SoVer      (so mostra o que faria e a RAM livre; nao altera nada)
#      .\scripts\04-turbo.ps1             (nivel Seguro + animacoes)
#      .\scripts\04-turbo.ps1 -ComApps    (tambem apps de fabrica que voce nao usa)
param([string]$Tv, [switch]$ComApps, [switch]$SoVer)
. "$PSScriptRoot\common.ps1"

$dirs = @(Get-BackupDirs)
if ($dirs.Count -eq 0) { throw 'Rode .\scripts\01-backup.ps1 primeiro.' }
$frozenLog = Join-Path $dirs[-1].FullName 'frozen.txt'

# Nivel Seguro: rodam em segundo plano e nao servem para nada com o Lumen como tela inicial.
$safe = [ordered]@{
    'com.google.android.tvrecommendations'  = 'Recomendacoes da tela inicial antiga (sincroniza em segundo plano)'
    'com.google.android.backdrop'           = 'Protetor de tela do Google (baixa fotos; o Lumen tem o Aerial)'
    'com.google.android.feedback'           = 'Envio de feedback/diagnostico ao Google'
    'com.google.android.play.games'         = 'Play Games (sincroniza conta em segundo plano)'
    'com.google.android.syncadapters.calendar' = 'Sincronizacao de agenda (inutil na TV)'
    'org.droidtv.tv.frameworklogger'        = 'Telemetria da Philips (registro de uso)'
    'org.droidtv.nettvregistration'         = 'Cadastro/estatisticas Philips Smart TV'
    'org.droidtv.candeebug'                 = 'Coletor de logs de depuracao da Philips'
    'com.tpv.xmic.ots.cms.client'           = 'Conteudo promocional da TP Vision'
    'org.droidtv.nettv.market'              = 'Loja de apps antiga da Philips (App Gallery)'
    'fusion.android.tv.demo'                = 'Modo demonstracao de loja'
}

# Nivel Apps: apps de fabrica que voce nao usa (cada um volta com restore.ps1).
$apps = [ordered]@{
    'tv.pluto.android'                      = 'Pluto TV (anuncios, servico de canais)'
    'com.google.android.videos'             = 'Google TV / Play Filmes'
    'org.droidtv.android.fitness'           = 'Philips Fitness'
    'com.google.android.youtube.tvkids'     = 'YouTube Kids'
    'com.google.android.youtube.tvmusic'    = 'YouTube Music (voce usa o Spotify)'
    'com.amazon.amazonvideo.livingroom'     = 'Prime Video'
}

# Animacoes do sistema. animator_duration_scale fica como esta: ele controla as animacoes de foco do Lumen.
$anim = [ordered]@{ 'window_animation_scale' = '0.5'; 'transition_animation_scale' = '0.5' }

function Show-FreeRam([string]$label) {
    $m = Invoke-Tv cat /proc/meminfo
    $tot = ($m | Select-String '^MemTotal:\s+(\d+)').Matches.Groups[1].Value
    $av = ($m | Select-String '^MemAvailable:\s+(\d+)').Matches.Groups[1].Value
    if ($tot -and $av) {
        Write-Host ("RAM livre {0}: {1} MB de {2} MB" -f $label, [int]([int64]$av / 1024), [int]([int64]$tot / 1024)) -ForegroundColor Cyan
    }
}

Connect-Tv $Tv
$installed = Invoke-Tv pm path $Pkg
if (-not ($installed -match 'package:')) { throw 'O Lumen nao esta instalado. Nada foi alterado.' }

$enabled = @(Get-TvPackages '-e')
$list = [ordered]@{}
foreach ($k in $safe.Keys) { if ($enabled -contains $k) { $list[$k] = $safe[$k] } }
if ($ComApps) { foreach ($k in $apps.Keys) { if ($enabled -contains $k) { $list[$k] = $apps[$k] } } }

Write-Host ''
Show-FreeRam 'agora'
Write-Host ''
if ($list.Count -eq 0) {
    Write-Host 'Nenhum pacote para congelar: tudo ja esta congelado.' -ForegroundColor Green
} else {
    Write-Host 'Vai congelar (pm disable-user --user 0, reversivel com .\restore.ps1):' -ForegroundColor Yellow
    foreach ($k in $list.Keys) { Write-Host ("  {0,-42} {1}" -f $k, $list[$k]) }
}
Write-Host 'Animacoes do sistema:' -ForegroundColor Yellow
foreach ($k in $anim.Keys) {
    $cur = ("" + (Invoke-Tv settings get global $k)).Trim()
    Write-Host ("  {0,-30} {1} -> {2}" -f $k, $cur, $anim[$k])
}
Write-Host ''
if ($SoVer) { Write-Host 'Modo -SoVer: nada foi alterado.' -ForegroundColor Green; return }

$go = Read-Host 'Digite CONGELAR para continuar (qualquer outra coisa cancela)'
if ($go -ne 'CONGELAR') { Write-Host 'Cancelado. Nada foi alterado.'; return }

foreach ($k in $list.Keys) {
    $res = Invoke-Tv pm disable-user --user 0 $k
    Write-Host "  $res"
    if ("$res" -match 'disabled') { Add-Content -Path $frozenLog -Value $k -Encoding ascii }
}
foreach ($k in $anim.Keys) { Invoke-Tv settings put global $k $anim[$k] | Out-Null }

# Libera a memoria que os processos em segundo plano ocupavam.
Invoke-Tv am kill-all | Out-Null
Start-Sleep -Seconds 3
Show-FreeRam 'depois'

Write-Host ''
Write-Host "Registro do que foi congelado: $frozenLog" -ForegroundColor Green
Write-Host 'Recomendado: reinicie a TV agora (adb reboot ou tire da tomada por 30 s).'
Write-Host 'Para desfazer tudo (pacotes e animacoes): .\restore.ps1'
