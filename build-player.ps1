# Compila o Lumen Play (player IPTV) direto com aapt2 + javac + d8 + apksigner (sem Gradle).
# Usa as mesmas ferramentas e a mesma chave do launcher (scripts\setup-toolchain.ps1).
# Saida: build\lumen-play.apk
. "$PSScriptRoot\scripts\common.ps1"
$ErrorActionPreference = 'Stop'

$sdk = Find-Sdk
$jdk = Find-Jdk
if (-not $sdk -or -not $jdk) { throw 'SDK/JDK nao encontrados. Rode primeiro: scripts\setup-toolchain.ps1' }
$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"

$bt = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory |
    Sort-Object { [version](($_.Name -split '-')[0]) } -Descending | Select-Object -First 1 -ExpandProperty FullName
$plat = Get-ChildItem (Join-Path $sdk 'platforms') -Directory | Where-Object { $_.Name -match '^android-\d+$' } |
    Sort-Object { [int]($_.Name -replace 'android-', '') } -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $bt -or -not $plat) { throw 'build-tools ou platforms ausentes no SDK.' }
$androidJar = Join-Path $plat 'android.jar'
Write-Host "build-tools: $bt"
Write-Host "platform:    $plat"

$src = Join-Path $Root 'player'
$out = Join-Path $Root 'build'
$tmp = Join-Path $out 'tmp-player'
if (Test-Path $tmp) { Remove-Item -Recurse -Force $tmp }
New-Item -ItemType Directory -Force "$tmp\gen", "$tmp\classes", "$tmp\dex" | Out-Null

function Invoke-Step([string]$Exe, [string[]]$ArgList) {
    # Avisos no stderr (javac, d8, keytool) nao devem abortar; so o codigo de saida conta.
    $old = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & $Exe @ArgList 2>&1 | ForEach-Object { "$_" } | Out-Host
    } finally {
        $ErrorActionPreference = $old
    }
    if ($LASTEXITCODE -ne 0) { throw "Falhou: $(Split-Path $Exe -Leaf) $($ArgList -join ' ')" }
}

$versionCode = [int]((Get-Date) - [datetime]'2026-01-01').TotalMinutes
$versionName = '1.0.' + (Get-Date -Format 'yyMMdd.HHmm')

# 1) Recursos
Invoke-Step "$bt\aapt2.exe" @('compile', '--dir', "$src\res", '-o', "$tmp\res.zip")
$link = @('link', '-o', "$tmp\base.apk", '-I', $androidJar, '--manifest', "$src\AndroidManifest.xml",
    '--java', "$tmp\gen", '--min-sdk-version', '26', '--target-sdk-version', '34',
    '--version-code', "$versionCode", '--version-name', $versionName, "$tmp\res.zip")
if (Test-Path "$src\assets") { $link += @('-A', "$src\assets") }
Invoke-Step "$bt\aapt2.exe" $link

# 2) Java -> .class (argfile com barras normais e aspas, por causa dos espacos no caminho)
$files = Get-ChildItem "$src\java", "$tmp\gen" -Recurse -Filter *.java | ForEach-Object { '"' + ($_.FullName -replace '\\', '/') + '"' }
Set-Content -Path "$tmp\sources.txt" -Value $files -Encoding ascii
# O android.jar nao traz LambdaMetafactory.metafactory; o build-tools inclui os stubs que o javac precisa para lambdas.
$boot = $androidJar
$stubs = Join-Path $bt 'core-lambda-stubs.jar'
if (Test-Path $stubs) { $boot = "$androidJar;$stubs" }
Invoke-Step "$jdk\bin\javac.exe" @('-encoding', 'UTF-8', '-source', '8', '-target', '8', '-bootclasspath', $boot,
    '-Xlint:-options', '-nowarn', '-d', "$tmp\classes", "@$tmp\sources.txt")

# 3) .class -> classes.dex
Invoke-Step "$jdk\bin\jar.exe" @('cf', "$tmp\classes.jar", '-C', "$tmp\classes", '.')
Invoke-Step "$bt\d8.bat" @('--release', '--min-api', '26', '--lib', $androidJar, '--output', "$tmp\dex", "$tmp\classes.jar")

# 4) Empacota, alinha e assina
Push-Location "$tmp\dex"
try { Invoke-Step "$bt\aapt.exe" @('add', "$tmp\base.apk", 'classes.dex') } finally { Pop-Location }
Invoke-Step "$bt\zipalign.exe" @('-p', '-f', '4', "$tmp\base.apk", "$tmp\aligned.apk")

$ksDir = Join-Path $Root 'keystore'
$ks = Join-Path $ksDir 'lumen.jks'
if (-not (Test-Path $ks)) {
    New-Item -ItemType Directory -Force $ksDir | Out-Null
    # Chave local de assinatura (so para instalar na sua TV). Guarde-a: atualizacoes precisam da mesma chave.
    Invoke-Step "$jdk\bin\keytool.exe" @('-genkeypair', '-keystore', $ks, '-alias', 'lumen', '-keyalg', 'RSA',
        '-keysize', '2048', '-validity', '10000', '-storepass', 'android', '-keypass', 'android',
        '-dname', 'CN=Lumen Launcher')
}
$apk = Join-Path $out 'lumen-play.apk'
Invoke-Step "$bt\apksigner.bat" @('sign', '--ks', $ks, '--ks-key-alias', 'lumen', '--ks-pass', 'pass:android',
    '--key-pass', 'pass:android', '--out', $apk, "$tmp\aligned.apk")

$kb = [math]::Round((Get-Item $apk).Length / 1KB, 1)
Write-Host ''
Write-Host "APK: $apk  ($kb KB)" -ForegroundColor Green
if ($kb -gt 2048) { Write-Warning 'APK acima de 2 MB (meta do projeto).' }
