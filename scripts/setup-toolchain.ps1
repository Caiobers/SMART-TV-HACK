# Instala o minimo para compilar o launcher SEM Android Studio e SEM Gradle:
#   - Microsoft OpenJDK 17 (zip, sem instalador, sem admin)
#   - Android command-line tools + platform-tools (adb) + build-tools 34 + platform android-34
# Tudo vai para %USERPROFILE%\.lumen-toolchain (apague a pasta para desinstalar).
# Download total aproximado: 450 MB. Voce precisara ACEITAR a licenca do Android SDK.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$tc = Join-Path $env:USERPROFILE '.lumen-toolchain'
$sdk = Join-Path $tc 'android-sdk'
$dl = Join-Path $tc 'downloads'
New-Item -ItemType Directory -Force $tc, $sdk, $dl | Out-Null

$jdkUrl = 'https://aka.ms/download-jdk/microsoft-jdk-17-windows-x64.zip'
$cltUrl = 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip'

# 1) JDK
$jdk = Get-ChildItem $tc -Directory -Filter 'jdk*' | Select-Object -First 1
if (-not $jdk) {
    Write-Host 'Baixando JDK 17...'
    $zip = Join-Path $dl 'jdk17.zip'
    Invoke-WebRequest -UseBasicParsing $jdkUrl -OutFile $zip
    Expand-Archive $zip -DestinationPath $tc -Force
    $jdk = Get-ChildItem $tc -Directory -Filter 'jdk*' | Select-Object -First 1
}
$env:JAVA_HOME = $jdk.FullName
$env:Path = "$($jdk.FullName)\bin;$env:Path"
Write-Host "JDK: $($jdk.FullName)" -ForegroundColor Green

# 2) Android command-line tools
$latest = Join-Path $sdk 'cmdline-tools\latest'
if (-not (Test-Path (Join-Path $latest 'bin\sdkmanager.bat'))) {
    Write-Host 'Baixando Android command-line tools...'
    $zip = Join-Path $dl 'cmdline-tools.zip'
    Invoke-WebRequest -UseBasicParsing $cltUrl -OutFile $zip
    $tmp = Join-Path $dl 'clt'
    if (Test-Path $tmp) { Remove-Item -Recurse -Force $tmp }
    Expand-Archive $zip -DestinationPath $tmp -Force
    New-Item -ItemType Directory -Force (Join-Path $sdk 'cmdline-tools') | Out-Null
    if (Test-Path $latest) { Remove-Item -Recurse -Force $latest }
    Move-Item (Join-Path $tmp 'cmdline-tools') $latest
}
$sdkmanager = Join-Path $latest 'bin\sdkmanager.bat'

# 3) Licencas (interativo: leia e responda 'y')
Write-Host ''
Write-Host 'Leia e aceite as licencas do Android SDK (responda y):' -ForegroundColor Yellow
& $sdkmanager "--sdk_root=$sdk" --licenses

# 4) Pacotes
Write-Host 'Instalando platform-tools, build-tools 34 e android-34...'
& $sdkmanager "--sdk_root=$sdk" 'platform-tools' 'build-tools;34.0.0' 'platforms;android-34'
if ($LASTEXITCODE -ne 0) { throw 'sdkmanager falhou.' }

Write-Host ''
Write-Host "Pronto. SDK em $sdk" -ForegroundColor Green
Write-Host 'Proximo passo: .\build.ps1'
