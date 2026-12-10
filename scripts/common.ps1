# Funcoes compartilhadas pelos scripts. Carregue com:  . "$PSScriptRoot\common.ps1"
$ErrorActionPreference = 'Continue'
$Script:Root = Split-Path -Parent $PSScriptRoot
$Script:Pkg = 'com.lumen.launcher'
$Script:Toolchain = Join-Path $env:USERPROFILE '.lumen-toolchain'
$Script:Backups = Join-Path $Script:Root 'backups'

function Find-Sdk {
    if ($env:ANDROID_HOME -and (Test-Path $env:ANDROID_HOME)) { return $env:ANDROID_HOME }
    $p = Join-Path $Script:Toolchain 'android-sdk'
    if (Test-Path $p) { return $p }
    $p2 = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
    if (Test-Path $p2) { return $p2 }
    return $null
}

function Find-Jdk {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) { return $env:JAVA_HOME }
    $d = Get-ChildItem $Script:Toolchain -Directory -Filter 'jdk*' -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if ($d) { return $d.FullName }
    return $null
}

function Get-AdbPath {
    $sdk = Find-Sdk
    if ($sdk) {
        $a = Join-Path $sdk 'platform-tools\adb.exe'
        if (Test-Path $a) { return $a }
    }
    $c = Get-Command adb -ErrorAction SilentlyContinue
    if ($c) { return $c.Source }
    throw 'adb nao encontrado. Rode primeiro: scripts\setup-toolchain.ps1'
}

# Conecta na TV por ADB via rede. O IP fica salvo em tv.txt para os proximos scripts.
function Connect-Tv([string]$Tv) {
    $Script:Adb = Get-AdbPath
    $cfg = Join-Path $Script:Root 'tv.txt'
    if (-not $Tv -and (Test-Path $cfg)) { $Tv = (Get-Content $cfg -Raw).Trim() }
    if (-not $Tv) { throw 'Informe o IP da TV, ex.: -Tv 192.168.0.50  (fica salvo em tv.txt)' }
    if ($Tv -notmatch ':\d+$') { $Tv = "${Tv}:5555" }
    Set-Content -Path $cfg -Value $Tv -Encoding ascii
    & $Script:Adb connect $Tv | Out-Host
    $state = & $Script:Adb -s $Tv get-state
    if ("$state".Trim() -ne 'device') {
        throw "TV $Tv nao esta pronta (estado: '$state'). Ative 'Depuracao USB/ADB' na TV, aceite o pedido na tela e rode de novo."
    }
    $Script:Serial = $Tv
    Write-Host "Conectado a $Tv" -ForegroundColor Green
}

# Executa 'adb shell <comando>' e devolve as linhas de saida.
# Funcao simples (sem param): assim flags como -a, -c, -n e --user chegam intactas ao adb.
function Invoke-Tv {
    $Cmd = $args
    & $Script:Adb -s $Script:Serial shell @Cmd
}

function Get-TvPackages([string]$Flag) {
    $args2 = @('pm', 'list', 'packages')
    if ($Flag) { $args2 += $Flag }
    Invoke-Tv @args2 | ForEach-Object { ($_ -replace '^package:', '').Trim() } | Where-Object { $_ }
}

function Get-BackupDirs {
    Get-ChildItem $Script:Backups -Directory -ErrorAction SilentlyContinue | Sort-Object Name
}

function Get-HomeActivity {
    $out = Invoke-Tv cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
    return ($out | Where-Object { $_ -match '/' } | Select-Object -Last 1)
}
