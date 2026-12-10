# Diagnostico da protecao de tela Aerial: abre a protecao na hora, espera 45 s e salva o log em diag-aerial.txt.
# Nao altera nada na TV.
param([string]$Tv)
. "$PSScriptRoot\scripts\common.ps1"
Connect-Tv $Tv
$out = Join-Path $Root 'diag-aerial.txt'
& $Adb -s $Serial logcat -c
Write-Host 'Abrindo a protecao de tela na TV... aguarde 45 segundos sem mexer no controle.' -ForegroundColor Yellow
Invoke-Tv am start -n "$Pkg/$Pkg.MainActivity" --ez saver true | Out-Null
Start-Sleep -Seconds 45
$log = & $Adb -s $Serial logcat -d -v time
$keep = $log | Select-String -Pattern 'LumenAerial|NuPlayer|GenericSource|NuCachedSource|MediaPlayer|MPEG4Extractor|MediaCodec|ACodec|OMX|C2|SSL|Cert|HTTP|lumen' |
    ForEach-Object { $_.Line }
$info = @(
    "screensaver_enabled=$(Invoke-Tv settings get secure screensaver_enabled)",
    "screensaver_components=$(Invoke-Tv settings get secure screensaver_components)",
    "sleep_timeout=$(Invoke-Tv settings get secure sleep_timeout)",
    "screen_off_timeout=$(Invoke-Tv settings get system screen_off_timeout)",
    '----'
)
($info + $keep) | Set-Content -Path $out -Encoding utf8
Write-Host "Pronto: $out ($($keep.Count) linhas)" -ForegroundColor Green
