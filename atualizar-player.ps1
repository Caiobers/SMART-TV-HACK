# Lumen Play (player IPTV): baixa o codigo novo (git pull), compila e instala/atualiza na TV.
# Nao mexe no launcher nem congela nada. Uso:  .\atualizar-player.ps1     (ou -SemPull para nao baixar)
param([string]$Tv, [switch]$SemPull)
. "$PSScriptRoot\scripts\common.ps1"
$ErrorActionPreference = 'Stop'
$PlayPkg = 'com.lumen.play'

if (-not $SemPull) {
    if (-not (Test-Path (Join-Path $Root '.git'))) {
        throw 'Esta pasta nao foi baixada com git clone. Rode com -SemPull ou veja o README.'
    }
    $git = Get-Command git -ErrorAction SilentlyContinue
    if (-not $git) { throw 'git nao encontrado. Instale com:  winget install --id Git.Git -e' }
    Write-Host 'Baixando a versao mais nova do GitHub...'
    & git -C $Root fetch origin main
    if ($LASTEXITCODE -ne 0) { throw 'git fetch falhou (veja a mensagem acima).' }
    # Igual ao atualizar.ps1: o codigo fica identico ao do GitHub; arquivos do .gitignore nao sao tocados.
    & git -C $Root reset --hard origin/main
    if ($LASTEXITCODE -ne 0) { throw 'git reset falhou (veja a mensagem acima).' }
}

& (Join-Path $Root 'build-player.ps1')
$apk = Join-Path $Root 'build\lumen-play.apk'
if (-not (Test-Path $apk)) { throw 'Compilacao falhou.' }

$ErrorActionPreference = 'Continue'
Connect-Tv $Tv
Write-Host 'Instalando o Lumen Play na TV...'
& $Adb -s $Serial install -r $apk | Out-Host
if ($LASTEXITCODE -ne 0) { throw 'Falha na instalacao.' }
Invoke-Tv am start -n "$PlayPkg/$PlayPkg.MainActivity" | Out-Null
Write-Host 'Pronto: o Lumen Play foi instalado e aberto na TV.' -ForegroundColor Green
