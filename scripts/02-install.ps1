# PASSO 2: instala o Lumen, concede as permissoes via ADB e pede confirmacao manual do botao Home.
# Nada do sistema e desativado aqui.
param([string]$Tv)
. "$PSScriptRoot\common.ps1"

$dirs = @(Get-BackupDirs)
if ($dirs.Count -eq 0) { throw 'Passo 1 obrigatorio: rode .\scripts\01-backup.ps1 antes de instalar.' }
$latest = $dirs[-1].FullName

$apk = Join-Path $Root 'build\lumen-launcher.apk'
if (-not (Test-Path $apk)) {
    Write-Host 'APK nao encontrado; compilando...'
    & (Join-Path $Root 'build.ps1')
    if (-not (Test-Path $apk)) { throw 'Compilacao falhou.' }
}

Connect-Tv $Tv
Write-Host "Instalando $apk ..."
& $Adb -s $Serial install -r $apk | Out-Host
if ($LASTEXITCODE -ne 0) { throw 'Falha na instalacao.' }

Write-Host ''
Write-Host 'Concedendo READ_EPG_DATA (Watch Next)...'
Invoke-Tv pm grant $Pkg com.android.providers.tv.permission.READ_EPG_DATA | Out-Host
Write-Host 'Tentando ACCESS_WATCH_NEXT_PROGRAMS (permissao privilegiada; a maioria das TVs recusa, e tudo bem)...'
Invoke-Tv pm grant $Pkg com.android.providers.tv.permission.ACCESS_WATCH_NEXT_PROGRAMS | Out-Host
Write-Host 'Liberando leitura do que esta tocando (YouTube, Spotify) para o "Continue Assistindo"...'
Invoke-Tv pm grant $Pkg android.permission.DUMP | Out-Host
Write-Host 'Liberando historico de uso (fallback de "Continue Assistindo")...'
Invoke-Tv appops set $Pkg GET_USAGE_STATS allow | Out-Host

$perm = Invoke-Tv dumpsys package $Pkg | Select-String 'READ_EPG_DATA|ACCESS_WATCH_NEXT_PROGRAMS'
$perm | ForEach-Object { Write-Host "  $($_.Line.Trim())" }

Write-Host ''
Write-Host 'Definindo o Lumen como tela inicial...'
Invoke-Tv cmd package set-home-activity --user 0 "$Pkg/$Pkg.MainActivity" | Out-Host
Invoke-Tv am start -n "$Pkg/$Pkg.MainActivity" | Out-Null

Write-Host ''
Write-Host '>>> Agora aperte o botao HOME do controle remoto.' -ForegroundColor Yellow
$a = Read-Host 'O Lumen apareceu ao apertar HOME? (s/n)'
if ($a -match '^[sS]') {
    Set-Content -Path (Join-Path $latest 'home-confirmed.txt') -Value (Get-Date -Format o) -Encoding ascii
    Write-Host 'Confirmado e registrado.' -ForegroundColor Green
    Write-Host 'Opcional, quando quiser: .\scripts\03-freeze.ps1  (congela launcher de fabrica e anuncios)'
} else {
    Write-Host 'Sem problema: nada foi congelado e o launcher de fabrica continua intacto.'
    Write-Host 'Algumas TVs prendem o HOME ao launcher de fabrica enquanto ele estiver ativo.'
    Write-Host 'Se o Lumen abriu e funciona (ele foi aberto agora pelo ADB), voce pode rodar'
    Write-Host '.\scripts\03-freeze.ps1 -HomeLockedByVendor  -- e .\restore.ps1 desfaz tudo.'
}
