# Atualiza tudo com um comando: baixa o codigo novo (git pull), compila e reinstala na TV.
# Backups, chave de assinatura, tv.txt e o logo do PlayStation ficam nesta pasta e nunca sao apagados
# (estao no .gitignore). Nada e congelado ou desativado aqui.
param([string]$Tv, [switch]$SemPull)
. "$PSScriptRoot\scripts\common.ps1"
$ErrorActionPreference = 'Stop'

if (-not $SemPull) {
    if (-not (Test-Path (Join-Path $Root '.git'))) {
        throw 'Esta pasta nao foi baixada com git clone. Veja o README (secao "Atualizar com um comando").'
    }
    $git = Get-Command git -ErrorAction SilentlyContinue
    if (-not $git) { throw 'git nao encontrado. Instale com:  winget install --id Git.Git -e' }
    Write-Host 'Baixando a versao mais nova do GitHub...'
    & git -C $Root fetch origin main
    if ($LASTEXITCODE -ne 0) { throw 'git fetch falhou (veja a mensagem acima).' }
    # O codigo desta pasta sempre fica igual ao do GitHub (copias locais de scripts sao substituidas).
    # Arquivos do .gitignore (backups, keystore, tv.txt, logos) e arquivos novos seus nao sao tocados.
    & git -C $Root reset --hard origin/main
    if ($LASTEXITCODE -ne 0) { throw 'git reset falhou (veja a mensagem acima).' }
}

& (Join-Path $Root 'build.ps1')
$apk = Join-Path $Root 'build\lumen-launcher.apk'
if (-not (Test-Path $apk)) { throw 'Compilacao falhou.' }

$ErrorActionPreference = 'Continue'
Connect-Tv $Tv
Write-Host 'Instalando na TV...'
& $Adb -s $Serial install -r $apk | Out-Host
if ($LASTEXITCODE -ne 0) { throw 'Falha na instalacao.' }
Write-Host 'Liberando leitura do que esta tocando (Continue Assistindo do YouTube/Spotify)...'
Invoke-Tv pm grant $Pkg android.permission.DUMP | Out-Host
Invoke-Tv am start -n "$Pkg/$Pkg.MainActivity" | Out-Null
Write-Host 'Pronto: o Lumen foi atualizado e aberto na TV.' -ForegroundColor Green
