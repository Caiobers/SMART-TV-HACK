# PASSO 3 (opcional): congela o launcher de fabrica, recomendacoes/anuncios e telemetria.
# Usa SOMENTE 'pm disable-user --user 0' (100% reversivel com .\restore.ps1).
# Pergunta pacote a pacote; nunca toca em Cast, Bluetooth, audio, voz, Play Services ou entradas de TV.
param([string]$Tv, [switch]$HomeLockedByVendor)
. "$PSScriptRoot\common.ps1"

$dirs = @(Get-BackupDirs)
if ($dirs.Count -eq 0) { throw 'Rode .\scripts\01-backup.ps1 primeiro.' }
$confirmed = $dirs | Where-Object { Test-Path (Join-Path $_.FullName 'home-confirmed.txt') }
if (-not $confirmed -and -not $HomeLockedByVendor) {
    throw 'O botao Home ainda nao foi confirmado no Lumen (passo 2). Rode .\scripts\02-install.ps1.'
}
$latest = $dirs[-1].FullName
$frozenLog = Join-Path $latest 'frozen.txt'

Connect-Tv $Tv
$installed = Invoke-Tv pm path $Pkg
if (-not ($installed -match 'package:')) { throw 'O Lumen nao esta instalado. Nada foi alterado.' }

# Nunca congelar (mesmo que pareca telemetria):
$protectedExact = @(
    'android', 'com.android.systemui', 'com.android.settings', 'com.android.tv.settings', 'com.android.vending',
    'com.google.android.gms', 'com.google.android.gsf', 'com.google.android.apps.mediashell',
    'com.google.android.katniss', 'com.google.android.googlequicksearchbox', 'com.google.android.tts',
    'com.google.android.speech.pumpkin', 'com.android.bluetooth', 'com.google.android.tv.remote.service',
    'com.android.providers.tv', 'com.google.android.tv', 'com.android.tv', 'com.google.android.tvsetup',
    'com.android.providers.settings', 'com.android.providers.media', 'com.android.shell', $Pkg
)
$protectedWords = 'bluetooth|audio|sound|dolby|dts|cast|mediashell|voice|speech|katniss|assistant|remote|' +
    'hdmi|cec|tvinput|inputmethod|keyboard|\.gms|gsf|vending|systemui|framework|permission|provider|' +
    'packageinstaller|setupwizard|wifi|network|connectivity|bluetooth|nfc|telephony'

function Test-Protected([string]$p) {
    if ($protectedExact -contains $p) { return $true }
    return ($p -match $protectedWords)
}

$enabled = @(Get-TvPackages '-e')
$candidates = New-Object System.Collections.ArrayList

# 1) Launcher de fabrica (o que respondia ao Home no backup) + launchers Google conhecidos
$origHome = ''
$hf = Join-Path $dirs[0].FullName 'home-activity.txt'
if (Test-Path $hf) { $origHome = ((Get-Content $hf -Raw).Trim() -split '/')[0] }
$launchers = @($origHome, 'com.google.android.tvlauncher', 'com.google.android.apps.tv.launcherx',
    'com.google.android.leanbacklauncher') | Where-Object { $_ -and $_ -ne $Pkg -and $_ -ne 'com.android.tv.settings' } |
    Select-Object -Unique
foreach ($p in $launchers) { if ($enabled -contains $p) { [void]$candidates.Add(@($p, 'Launcher de fabrica', 's')) } }
if ($enabled -contains 'com.google.android.apps.tv.launcherx' -and $enabled -contains 'com.google.android.tungsten.setupwraith') {
    [void]$candidates.Add(@('com.google.android.tungsten.setupwraith', 'Google TV: reativa o launcher de fabrica se ficar ligado', 's'))
}

# 2) Recomendacoes patrocinadas / anuncios conhecidos
$ads = [ordered]@{
    'com.google.android.tvrecommendations'               = 'Recomendacoes da tela inicial antiga'
    'com.google.android.leanbacklauncher.recommendations' = 'Recomendacoes do launcher Leanback'
    'com.google.android.apps.tv.dreamx'                  = 'Protetor de tela com sugestoes (Google TV)'
    'com.google.android.feedback'                        = 'Envio de feedback/diagnostico'
    'com.google.android.adservices.api'                  = 'Servicos de anuncios (Privacy Sandbox)'
}
foreach ($k in $ads.Keys) { if ($enabled -contains $k -and -not (Test-Protected $k)) { [void]$candidates.Add(@($k, $ads[$k], 's')) } }

# 3) Sugestoes por nome (telemetria do fabricante) - padrao NAO, revise com calma
$listed = $candidates | ForEach-Object { $_[0] }
foreach ($p in $enabled) {
    if ($listed -contains $p -or (Test-Protected $p)) { continue }
    if ($p -match 'analytic|telemetr|tracker|tracking|logger|crashreport|dmclient|\.ads\.|adsdk|advert|marketing|usercenter\.report') {
        [void]$candidates.Add(@($p, 'Sugestao por nome (revise antes)', 'n'))
    }
}

if ($candidates.Count -eq 0) { Write-Host 'Nada para congelar.'; return }

Write-Host ''
Write-Host 'Candidatos a congelar (pm disable-user --user 0, reversivel):' -ForegroundColor Yellow
foreach ($c in $candidates) { Write-Host ("  {0,-55} {1}" -f $c[0], $c[1]) }
Write-Host ''
$go = Read-Host 'Digite CONGELAR para revisar um por um (qualquer outra coisa cancela)'
if ($go -ne 'CONGELAR') { Write-Host 'Cancelado. Nada foi alterado.'; return }

foreach ($c in $candidates) {
    $p = $c[0]; $why = $c[1]; $def = $c[2]
    $hint = if ($def -eq 's') { '[S/n]' } else { '[s/N]' }
    $ans = Read-Host "Congelar $p ($why)? $hint"
    if (-not $ans) { $ans = $def }
    if ($ans -notmatch '^[sS]') { continue }
    $res = Invoke-Tv pm disable-user --user 0 $p
    Write-Host "  $res"
    if ("$res" -match 'disabled') { Add-Content -Path $frozenLog -Value $p -Encoding ascii }
}

Write-Host ''
Write-Host "Registro do que foi congelado: $frozenLog" -ForegroundColor Green
Write-Host 'Aperte HOME no controle para conferir. Para desfazer tudo: .\restore.ps1'
