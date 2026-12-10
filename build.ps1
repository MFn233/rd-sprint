# RDSprint build script - no Gradle required.
#
# Compiles src/main/java with javac, then packages classes + resources into
# build/libs/<archives_base_name>-<version>.jar.
#
# Useful on machines where Gradle cannot download distributions or plugins
# (e.g. TLS proxies causing "PKIX path building failed").
#
#   .\build.ps1
#   .\build.ps1 -Libraries 'D:\PCL\.minecraft\libraries' -Jdk 'C:\Program Files\Java\azul-1.8.0_482'
#
param(
    [string]$Libraries = 'D:\PCL\.minecraft\libraries',
    [string]$Jdk = ''
)

$ErrorActionPreference = 'Stop'
$root = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }
Set-Location $root

function Find-Javac {
    param([string]$Preferred)
    $candidates = @()
    if ($Preferred) { $candidates += (Join-Path $Preferred 'bin\javac.exe') }
    if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME 'bin\javac.exe') }
    $candidates += 'C:\Program Files\Java\azul-1.8.0_482\bin\javac.exe'
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path $candidate)) { return $candidate }
    }
    $onPath = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    throw 'javac not found: install JDK 8 or pass -Jdk <JDK folder>'
}

function Find-Lib {
    param([string]$Relative)
    $path = Join-Path $Libraries $Relative
    if (Test-Path $path) { return $path }
    $leaf = Split-Path $Relative -Leaf
    $found = Get-ChildItem -Path $Libraries -Recurse -Filter $leaf -ErrorAction SilentlyContinue |
             Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($found) { return $found.FullName }
    throw "missing library: $Relative (point -Libraries at .minecraft\libraries)"
}

function Read-Properties {
    param([string]$Path)
    $map = @{}
    foreach ($line in Get-Content $Path -Encoding UTF8) {
        $trimmed = $line.Trim()
        if ($trimmed -eq '' -or $trimmed.StartsWith('#')) { continue }
        $index = $trimmed.IndexOf('=')
        if ($index -lt 1) { continue }
        $map[$trimmed.Substring(0, $index).Trim()] = $trimmed.Substring($index + 1).Trim()
    }
    return $map
}

$props = Read-Properties (Join-Path $root 'gradle.properties')
$version = $props['version']
$outJar = Join-Path $root ('build\libs\' + $props['archives_base_name'] + '-' + $version + '.jar')

$vanilla = Join-Path $root 'libs\rd-132211-launcher.jar'
if (-not (Test-Path $vanilla)) { throw "missing $vanilla" }

$classpath = @(
    $vanilla,
    (Find-Lib 'net\fabricmc\fabric-loader\0.17.3\fabric-loader-0.17.3.jar'),
    (Find-Lib 'net\fabricmc\sponge-mixin\0.16.5+mixin.0.8.7\sponge-mixin-0.16.5+mixin.0.8.7.jar'),
    (Find-Lib 'org\apache\logging\log4j\log4j-api\2.19.0\log4j-api-2.19.0.jar'),
    (Find-Lib 'com\google\code\gson\gson\2.10\gson-2.10.jar'),
    (Find-Lib 'org\lwjgl\lwjgl\lwjgl\2.9.4+legacyfabric.15\lwjgl-2.9.4+legacyfabric.15.jar')
) -join ';'

$javac = Find-Javac $Jdk

$classes = Join-Path $root 'build\classes'
$resources = Join-Path $root 'build\resources'
if (Test-Path $classes) { Remove-Item $classes -Recurse -Force }
if (Test-Path $resources) { Remove-Item $resources -Recurse -Force }
New-Item -ItemType Directory -Force -Path $classes, $resources | Out-Null

$sources = Get-ChildItem (Join-Path $root 'src\main\java') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName }
& $javac -proc:none -encoding UTF-8 -source 8 -target 8 -cp $classpath -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

# Fill the placeholders that Gradle's processResources would expand.
$modJson = Get-Content (Join-Path $root 'src\main\resources\fabric.mod.json') -Raw -Encoding UTF8
$modJson = $modJson.Replace('${mod_id}', $props['mod_id'])
$modJson = $modJson.Replace('${version}', $version)
$modJson = $modJson.Replace('${mod_name}', $props['mod_name'])
$modJson = $modJson.Replace('${description}', $props['mod_description'])
$modJson = $modJson.Replace('${license}', $props['mod_license'])
$modJson = $modJson.Replace('${authors}', $props['mod_authors'])
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText((Join-Path $resources 'fabric.mod.json'), $modJson, $utf8NoBom)
Copy-Item (Join-Path $root 'src\main\resources\rdsprint.mixins.json') $resources -Force

New-Item -ItemType Directory -Force -Path (Split-Path $outJar -Parent) | Out-Null
if (Test-Path $outJar) { Remove-Item $outJar -Force }
$jar = Join-Path (Split-Path $javac -Parent) 'jar.exe'
if (-not (Test-Path $jar)) { $jar = 'jar' }
& $jar cf $outJar -C $classes . -C $resources .
if ($LASTEXITCODE -ne 0) { throw 'jar packaging failed' }

Write-Host "OK  $outJar"
Get-ChildItem $outJar | Select-Object FullName, Length
