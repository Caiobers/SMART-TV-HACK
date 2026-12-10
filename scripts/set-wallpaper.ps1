# Envia uma imagem do PC para o Lumen (para TVs sem seletor de arquivos).
# Depois escolha na TV: Ajustes > Papel de parede > Imagem enviada via ADB.
# Uso: .\scripts\set-wallpaper.ps1 -Image C:\fotos\fundo.jpg
param([Parameter(Mandatory = $true)][string]$Image, [string]$Tv)
. "$PSScriptRoot\common.ps1"
if (-not (Test-Path $Image)) { throw "Arquivo nao encontrado: $Image" }
$ext = [IO.Path]::GetExtension($Image).ToLower()
if ($ext -notin @('.jpg', '.jpeg', '.png', '.webp')) { throw 'Use JPG, PNG ou WEBP.' }
if ($ext -eq '.jpeg') { $ext = '.jpg' }

Connect-Tv $Tv
$dir = "/sdcard/Android/data/$Pkg/files"
Invoke-Tv mkdir -p $dir | Out-Null
Invoke-Tv rm -f "$dir/wallpaper.jpg" "$dir/wallpaper.png" "$dir/wallpaper.webp" | Out-Null
& $Adb -s $Serial push $Image "$dir/wallpaper$ext" | Out-Host
if ($LASTEXITCODE -ne 0) { throw 'Falha ao enviar a imagem.' }
Write-Host 'Enviado. Na TV: Ajustes > Papel de parede > Imagem enviada via ADB' -ForegroundColor Green
