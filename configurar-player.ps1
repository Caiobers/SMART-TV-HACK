# Lumen Play: envia a SUA lista IPTV do notebook para a TV (mais facil que digitar com o controle).
# Nada fica salvo no notebook nem no GitHub: os dados vao direto para o app na TV, pelo ADB.
#
# Uso (pergunta tudo):           .\configurar-player.ps1
# Xtream Codes direto:           .\configurar-player.ps1 -Servidor http://exemplo.com:8080 -Usuario fulano
# Link M3U:                      .\configurar-player.ps1 -M3u "http://exemplo.com/get.php?username=...&type=m3u_plus"
# Opcional: -Formato ts|m3u8 (formato dos canais ao vivo)  -Epg <link XMLTV>  -Tv 192.168.x.x
# -NovaLista guarda como lista adicional (perfil) em vez de substituir a atual.
# O guia normalmente vem sozinho (xmltv.php do Xtream ou url-tvg da M3U); -Epg so se o seu provedor mandar outro link.
param([string]$Tv, [string]$Servidor, [string]$Usuario, [string]$Senha, [string]$M3u, [string]$Formato, [string]$Epg, [switch]$NovaLista)
. "$PSScriptRoot\scripts\common.ps1"
$ErrorActionPreference = 'Stop'
$PlayPkg = 'com.lumen.play'

# Aspas simples para o shell da TV: ' vira '\''
function Quote-Tv([string]$v) { "'" + ($v -replace "'", "'\''") + "'" }

if (-not $Servidor -and -not $M3u) {
    Write-Host ''
    Write-Host 'Como sua lista foi entregue?'
    Write-Host '  1) Xtream Codes (servidor + usuario + senha)'
    Write-Host '  2) Link M3U / M3U8'
    $op = Read-Host 'Escolha 1 ou 2'
    if ($op -eq '2') {
        $M3u = Read-Host 'Cole o link M3U'
    } else {
        $Servidor = Read-Host 'Servidor (ex.: http://exemplo.com:8080)'
    }
}

$extras = @()
if ($M3u) {
    $extras += @('--es', 'tipo', 'm3u', '--es', 'm3u', (Quote-Tv $M3u.Trim()))
} else {
    if (-not $Usuario) { $Usuario = Read-Host 'Usuario' }
    if (-not $Senha) {
        $sec = Read-Host 'Senha' -AsSecureString
        $Senha = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec))
    }
    if (-not $Servidor -or -not $Usuario) { throw 'Servidor e usuario sao obrigatorios.' }
    $extras += @('--es', 'tipo', 'xtream', '--es', 'servidor', (Quote-Tv $Servidor.Trim()),
        '--es', 'usuario', (Quote-Tv $Usuario.Trim()), '--es', 'senha', (Quote-Tv $Senha))
}
if ($Formato -in @('ts', 'm3u8')) { $extras += @('--es', 'formato', $Formato) }
if ($NovaLista) { $extras += @('--ez', 'nova', 'true') }
if ($Epg) { $extras += @('--es', 'epg', (Quote-Tv $Epg.Trim())) }

$ErrorActionPreference = 'Continue'
Connect-Tv $Tv
$installed = Invoke-Tv pm list packages $PlayPkg
if ("$installed" -notmatch [regex]::Escape("package:$PlayPkg")) {
    throw 'O Lumen Play ainda nao esta instalado na TV. Rode antes:  .\atualizar-player.ps1'
}
Write-Host 'Enviando a lista para o Lumen Play...'
$res = Invoke-Tv am start -n "$PlayPkg/.ConfigActivity" @extras
$res | Out-Host
if ("$res" -match 'Error') { throw 'A TV recusou o envio (veja a mensagem acima).' }
Write-Host 'Pronto: o Lumen Play abriu na TV e esta baixando sua lista (canais, filmes e series).' -ForegroundColor Green
Write-Host 'As capas e logos sao baixadas sozinhas conforme voce navega.'
