# Baixa o Media3 (ExoPlayer + HLS) e as dependencias dele, lendo os POMs do Maven.
# Fica em cache em build\deps: so baixa na primeira vez (ou quando a versao mudar).
# Uso (dentro do build-player.ps1):  $deps = Get-Media3Deps -Dest "$Root\build\deps" -Jdk $jdk
# Devolve uma lista de objetos: Name, Jar (classes), Rules (proguard do autor), Res (pasta res do AAR), Package.

$Script:Media3Version = '1.5.1'
$Script:MavenRepos = @('https://dl.google.com/dl/android/maven2', 'https://repo1.maven.org/maven2')

# So anotacoes de compilacao ou coisas que o app nao usa em tempo de execucao: nao baixar.
$Script:SkipGroups = @('org.jetbrains.kotlin', 'org.jetbrains', 'org.jspecify', 'org.checkerframework',
    'com.google.code.findbugs', 'com.google.errorprone', 'com.google.j2objc', 'org.jetbrains.kotlinx')
$Script:SkipArtifacts = @('com.google.guava:listenablefuture')
# Versoes que o POM herda de um pai (dependencyManagement) e nao declara direto.
$Script:PinnedVersions = @{ 'com.google.guava:failureaccess' = '1.0.2' }

function Get-MavenFile([string]$Group, [string]$Artifact, [string]$Version, [string]$Ext, [string]$Dest) {
    $file = Join-Path $Dest "$Artifact-$Version.$Ext"
    if (Test-Path $file) { return $file }
    $path = ($Group -replace '\.', '/') + "/$Artifact/$Version/$Artifact-$Version.$Ext"
    foreach ($repo in $Script:MavenRepos) {
        try {
            Invoke-WebRequest -UseBasicParsing -Uri "$repo/$path" -OutFile "$file.part" -ErrorAction Stop
            Move-Item -Force "$file.part" $file
            return $file
        } catch {
            Remove-Item -Force "$file.part" -ErrorAction SilentlyContinue
        }
    }
    return $null
}

function Get-Media3Deps([string]$Dest, [string]$Jdk) {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    $ProgressPreference = 'SilentlyContinue'
    $Dest = Join-Path $Dest "media3-$Script:Media3Version"
    New-Item -ItemType Directory -Force $Dest | Out-Null

    $queue = New-Object System.Collections.Queue
    $queue.Enqueue(@('androidx.media3', 'media3-exoplayer', $Script:Media3Version))
    $queue.Enqueue(@('androidx.media3', 'media3-exoplayer-hls', $Script:Media3Version))
    $seen = @{}
    $result = @()

    while ($queue.Count -gt 0) {
        $g, $a, $v = $queue.Dequeue()
        $key = "${g}:$a"
        if ($seen.ContainsKey($key)) { continue }
        $seen[$key] = $v

        $pomFile = Get-MavenFile $g $a $v 'pom' $Dest
        if (-not $pomFile) { throw "Nao consegui baixar $key`:$v (sem internet?)." }
        [xml]$pom = Get-Content -Raw $pomFile
        $packaging = "$($pom.project.packaging)"

        # Dependencias de execucao (compile/runtime), sem opcionais nem anotacoes.
        foreach ($d in @($pom.project.dependencies.dependency)) {
            if (-not $d) { continue }
            $dg = "$($d.groupId)"; $da = "$($d.artifactId)"; $dv = "$($d.version)"
            $scope = "$($d.scope)"
            if ($scope -and $scope -notin @('compile', 'runtime')) { continue }
            if ("$($d.optional)" -eq 'true') { continue }
            if ($dg -in $Script:SkipGroups -or "${dg}:$da" -in $Script:SkipArtifacts) { continue }
            $dv = $dv.Trim('[', ']', '(', ')')
            if (-not $dv -or $dv -match '\$\{') { $dv = $Script:PinnedVersions["${dg}:$da"] }
            if (-not $dv) { Write-Warning "Sem versao para ${dg}:$da (ignorado)."; continue }
            $queue.Enqueue(@($dg, $da, $dv))
        }

        if ($packaging -eq 'pom') { continue }
        $item = [pscustomobject]@{ Name = "$key`:$v"; Jar = $null; Rules = $null; Res = $null; Package = $null }
        $aar = if ($packaging -ne 'jar') { Get-MavenFile $g $a $v 'aar' $Dest } else { $null }
        if ($aar) {
            $x = Join-Path $Dest "$a-$v"
            if (-not (Test-Path "$x\.ok")) {
                if (Test-Path $x) { Remove-Item -Recurse -Force $x }
                New-Item -ItemType Directory -Force $x | Out-Null
                Push-Location $x
                try { & "$Jdk\bin\jar.exe" xf $aar } finally { Pop-Location }
                Set-Content "$x\.ok" 'ok'
            }
            if (Test-Path "$x\classes.jar") { $item.Jar = "$x\classes.jar" }
            if (Test-Path "$x\proguard.txt") { $item.Rules = "$x\proguard.txt" }
            if ((Test-Path "$x\res") -and (Get-ChildItem "$x\res" -Recurse -File | Select-Object -First 1)) {
                $item.Res = "$x\res"
                [xml]$man = Get-Content -Raw "$x\AndroidManifest.xml"
                $item.Package = "$($man.manifest.package)"
            }
            foreach ($lib in Get-ChildItem "$x\libs" -Filter *.jar -ErrorAction SilentlyContinue) {
                $result += [pscustomobject]@{ Name = "$key/$($lib.Name)"; Jar = $lib.FullName; Rules = $null; Res = $null; Package = $null }
            }
        } else {
            $item.Jar = Get-MavenFile $g $a $v 'jar' $Dest
            if (-not $item.Jar) { throw "Nao consegui baixar $key`:$v." }
        }
        $result += $item
    }
    Write-Host ("Media3 {0}: {1} bibliotecas" -f $Script:Media3Version, $result.Count)
    return $result
}
