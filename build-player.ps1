# Compila o Lumen Play (player IPTV) direto com aapt2 + javac + R8 + apksigner (sem Gradle).
# Usa as mesmas ferramentas e a mesma chave do launcher (scripts\setup-toolchain.ps1).
# Na primeira vez baixa o Media3 (ExoPlayer) do Maven do Google para build\deps (precisa de internet).
# O R8 remove tudo do Media3 que o app nao usa, para o APK ficar pequeno.
# Saida: build\lumen-play.apk
# -Solto: versao para dar a outras pessoas, sem as pessoas Caio/Luana e sem as fotos de assets\avatars.
#         No primeiro acesso o app pede o nome de quem vai usar. Saida: build\holos-tv-solto.apk
param([switch]$Solto)
. "$PSScriptRoot\scripts\common.ps1"
. "$PSScriptRoot\scripts\media3-deps.ps1"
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

# 0) Bibliotecas (Media3 + dependencias), em cache
$deps = @(Get-Media3Deps -Dest (Join-Path $out 'deps') -Jdk $jdk)
$libJars = @($deps | Where-Object { $_.Jar } | ForEach-Object { $_.Jar })

# 1) Recursos (do app e das bibliotecas que trazem res/)
Invoke-Step "$bt\aapt2.exe" @('compile', '--dir', "$src\res", '-o', "$tmp\res.zip")
$link = @('link', '-o', "$tmp\base.apk", '-I', $androidJar, '--manifest', "$src\AndroidManifest.xml",
    '--java', "$tmp\gen", '--proguard', "$tmp\aapt-rules.txt", '--auto-add-overlay',
    '--min-sdk-version', '26', '--target-sdk-version', '34',
    '--version-code', "$versionCode", '--version-name', $versionName)
$pkgs = @()
$n = 0
foreach ($d in $deps | Where-Object { $_.Res }) {
    $n++
    Invoke-Step "$bt\aapt2.exe" @('compile', '--dir', $d.Res, '-o', "$tmp\lib$n.zip")
    $link += @('-R', "$tmp\lib$n.zip")
    if ($d.Package) { $pkgs += $d.Package }
}
if ($pkgs.Count) { $link += @('--extra-packages', (($pkgs | Select-Object -Unique) -join ':')) }
$link += "$tmp\res.zip"
Invoke-Step "$bt\aapt2.exe" $link

# 2) Java -> .class (argfile com barras normais e aspas, por causa dos espacos no caminho)
$files = Get-ChildItem "$src\java", "$tmp\gen" -Recurse -Filter *.java | ForEach-Object { '"' + ($_.FullName -replace '\\', '/') + '"' }
Set-Content -Path "$tmp\sources.txt" -Value $files -Encoding ascii
# O android.jar nao traz LambdaMetafactory.metafactory; o build-tools inclui os stubs que o javac precisa para lambdas.
$boot = $androidJar
$stubs = Join-Path $bt 'core-lambda-stubs.jar'
if (Test-Path $stubs) { $boot = "$androidJar;$stubs" }
Invoke-Step "$jdk\bin\javac.exe" @('-encoding', 'UTF-8', '-source', '8', '-target', '8', '-bootclasspath', $boot,
    '-classpath', ($libJars -join ';'), '-Xlint:-options', '-nowarn', '-d', "$tmp\classes", "@$tmp\sources.txt")

# 3) .class + bibliotecas -> classes*.dex. R8 encolhe o Media3; se falhar, cai para o d8 (APK maior, mas funciona).
Invoke-Step "$jdk\bin\jar.exe" @('cf', "$tmp\classes.jar", '-C', "$tmp\classes", '.')
$r8 = @('-cp', "$bt\lib\d8.jar", 'com.android.tools.r8.R8', '--release', '--min-api', '26', '--lib', $androidJar,
    '--output', "$tmp\dex", '--pg-conf', "$src\proguard.pro", '--pg-conf', "$tmp\aapt-rules.txt")
foreach ($d in $deps | Where-Object { $_.Rules }) { $r8 += @('--pg-conf', $d.Rules) }
$r8 += "$tmp\classes.jar"
$r8 += $libJars
try {
    Invoke-Step "$jdk\bin\java.exe" $r8
} catch {
    Write-Warning "R8 falhou ($($_.Exception.Message)). Usando d8 sem encolher."
    Get-ChildItem "$tmp\dex" -File | Remove-Item -Force
    Invoke-Step "$bt\d8.bat" (@('--release', '--min-api', '26', '--lib', $androidJar, '--output', "$tmp\dex",
        "$tmp\classes.jar") + $libJars)
}

# 4) Empacota, alinha e assina
$dexFiles = @(Get-ChildItem "$tmp\dex" -Filter 'classes*.dex' | ForEach-Object { $_.Name })
Push-Location "$tmp\dex"
try { Invoke-Step "$bt\aapt.exe" (@('add', "$tmp\base.apk") + $dexFiles) } finally { Pop-Location }
# Assets (fotos das pessoas, fontes): o aapt2 -A grava subpastas com barra invertida no Windows
# ("assets/avatars\caio.png") e o app nao acha. Adiciona com caminhos relativos de barra normal.
if (Test-Path "$src\assets") {
    $assetFiles = @(Get-ChildItem "$src\assets" -Recurse -File | Where-Object { $_.Name -ne 'LEIA-ME.txt' } |
        Where-Object { -not ($Solto -and $_.FullName -like "*\avatars\*") } |
        ForEach-Object { 'assets/' + ($_.FullName.Substring("$src\assets".Length + 1) -replace '\\', '/') })
    if ($assetFiles.Count) {
        Push-Location $src
        try { Invoke-Step "$bt\aapt.exe" (@('add', "$tmp\base.apk") + $assetFiles) } finally { Pop-Location }
    }
}
if ($Solto) {
    # Marca da versao solta: o app ve assets/edition/solto e nao cria Caio/Luana.
    New-Item -ItemType Directory -Force "$tmp\ed\assets\edition" | Out-Null
    Set-Content -Path "$tmp\ed\assets\edition\solto" -Value 'solto' -Encoding ascii
    Push-Location "$tmp\ed"
    try { Invoke-Step "$bt\aapt.exe" @('add', "$tmp\base.apk", 'assets/edition/solto') } finally { Pop-Location }
}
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
$apk = Join-Path $out ($(if ($Solto) { 'holos-tv-solto.apk' } else { 'lumen-play.apk' }))
Invoke-Step "$bt\apksigner.bat" @('sign', '--ks', $ks, '--ks-key-alias', 'lumen', '--ks-pass', 'pass:android',
    '--key-pass', 'pass:android', '--out', $apk, "$tmp\aligned.apk")

$kb = [math]::Round((Get-Item $apk).Length / 1KB, 1)
Write-Host ''
Write-Host "APK: $apk  ($kb KB)" -ForegroundColor Green
# O player leva o Media3 (decodificacao HLS/TS); a meta de 2 MB vale para o launcher.
if ($kb -gt 4096) { Write-Warning 'APK do player acima de 4 MB: confira se o R8 rodou.' }
