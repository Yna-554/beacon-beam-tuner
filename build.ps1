#requires -Version 7.0
<#
Build script for Beacon Beam Tuner (Minecraft 26.2, Fabric, client-side).

Why javac + jar instead of Gradle/Loom:
  Minecraft 26.x uses the unobfuscated version line, so mod classes reference
  net.minecraft.* names directly and need no remapping. This script compiles
  against the exact client jar and libraries of the local PCL2 instance, then
  packages a ready-to-drop Fabric mod jar. No network access is required.

Usage:
  pwsh -NoProfile -File build.ps1
  pwsh -NoProfile -File build.ps1 -McVersionDir "D:\GEMS\PCL2\.minecraft\versions\樱花小镇"
#>
param(
    [string]$McVersionDir = 'D:\GEMS\PCL2\.minecraft\versions\樱花小镇',
    [string]$LibrariesDir = 'D:\GEMS\PCL2\.minecraft\libraries'
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$version = (Get-Content -LiteralPath (Join-Path $root 'version.txt') -Raw -Encoding UTF8).Trim()
$modId = 'beacon_beam_tuner'
$artifact = "beacon-beam-tuner-$version.jar"

$mcJar = Join-Path $McVersionDir '樱花小镇.jar'
$mcJson = Join-Path $McVersionDir '樱花小镇.json'
$modsDir = Join-Path $McVersionDir 'mods'
if (-not (Test-Path -LiteralPath $mcJar)) { throw "Client jar not found: $mcJar" }
if (-not (Test-Path -LiteralPath $mcJson)) { throw "Version json not found: $mcJson" }

$buildDir = Join-Path $root 'build'
$classesDir = Join-Path $buildDir 'classes'
$libsDir = Join-Path $buildDir 'libs'
if (Test-Path -LiteralPath $classesDir) { Remove-Item -LiteralPath $classesDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $classesDir, $libsDir | Out-Null

Add-Type -AssemblyName System.IO.Compression.FileSystem

function Resolve-LibraryPath([string]$name) {
    $parts = $name.Split(':')
    if ($parts.Count -lt 3) { return $null }
    if ($parts.Count -gt 3) { return $null } # classifier (natives etc.) - not needed for compilation
    $group, $art, $ver = $parts[0], $parts[1], $parts[2]
    $rel = ($group -replace '\.', '/') + "/$art/$ver/$art-$ver.jar"
    return (Join-Path $LibrariesDir $rel)
}

$json = Get-Content -LiteralPath $mcJson -Raw -Encoding UTF8 | ConvertFrom-Json
$cp = [System.Collections.Generic.List[string]]::new()
$cp.Add($mcJar)
$loaderJar = $null

foreach ($lib in $json.libraries) {
    $path = $null
    if ($lib.downloads -and $lib.downloads.artifact -and $lib.downloads.artifact.path) {
        $path = Join-Path $LibrariesDir $lib.downloads.artifact.path
    } else {
        $path = Resolve-LibraryPath $lib.name
    }
    if ($path -and (Test-Path -LiteralPath $path)) {
        $cp.Add($path)
        if ($lib.name -like 'net.fabricmc:fabric-loader:*') { $loaderJar = $path }
    }
}

if (-not $loaderJar) {
    $candidate = Get-ChildItem -LiteralPath (Join-Path $LibrariesDir 'net\fabricmc\fabric-loader') -Recurse -Filter 'fabric-loader-*.jar' |
        Sort-Object Name -Descending | Select-Object -First 1
    if ($candidate) { $loaderJar = $candidate.FullName; $cp.Add($loaderJar) }
}
if (-not $loaderJar) { throw 'fabric-loader jar not found; cannot resolve MixinExtras.' }

# Extract MixinExtras (bundled as a nested jar inside fabric-loader) so javac can see @WrapOperation / Operation.
$mixinextrasJar = Join-Path $libsDir 'mixinextras.jar'
Write-Host "Extracting MixinExtras from $loaderJar"
$zip = [System.IO.Compression.ZipFile]::OpenRead($loaderJar)
try {
    $entry = $zip.Entries | Where-Object { $_.FullName -like 'META-INF/jars/mixinextras-*.jar' } | Select-Object -First 1
    if (-not $entry) { throw 'MixinExtras nested jar not found inside fabric-loader.' }
    [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $mixinextrasJar, $true)
    Write-Host "  -> $($entry.FullName)"
} finally {
    $zip.Dispose()
}
$cp.Add($mixinextrasJar)

# Sodium (compile-only; provided by the game at runtime).
$sodiumJar = Get-ChildItem -LiteralPath $modsDir -Filter 'sodium-fabric-*.jar' | Select-Object -First 1
if (-not $sodiumJar) { throw "Sodium jar not found in $modsDir" }
$cp.Add($sodiumJar.FullName)

$sources = Get-ChildItem -LiteralPath (Join-Path $root 'src\main\java') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName }
if (-not $sources) { throw 'No Java sources found.' }

# NOTE: javac's @argfile parser treats '\' as an escape character inside quoted tokens,
# so every path written into the argfile must use forward slashes.
function To-ArgPath([string]$p) { return $p.Replace('\', '/') }

$argFile = Join-Path $buildDir 'javac.args'
$lines = [System.Collections.Generic.List[string]]::new()
$lines.Add('-encoding')
$lines.Add('UTF-8')
$lines.Add('--release')
$lines.Add('25')
$lines.Add('-Xlint:all,-processing')
$lines.Add('-d')
$lines.Add('"' + (To-ArgPath $classesDir) + '"')
$lines.Add('-cp')
$lines.Add('"' + ((($cp | ForEach-Object { To-ArgPath $_ }) -join ';')) + '"')
foreach ($s in $sources) { $lines.Add('"' + (To-ArgPath $s) + '"') }
Set-Content -LiteralPath $argFile -Value $lines -Encoding UTF8

Write-Host "Compiling $($sources.Count) source file(s) with $(java -version 2>&1 | Select-Object -First 1)"
& javac "@$argFile"
if ($LASTEXITCODE -ne 0) { throw "javac failed with exit code $LASTEXITCODE" }

# Copy resources over classes and expand ${version}.
Copy-Item -Path (Join-Path $root 'src\main\resources\*') -Destination $classesDir -Recurse -Force
$modJsonPath = Join-Path $classesDir 'fabric.mod.json'
$modJson = Get-Content -LiteralPath $modJsonPath -Raw -Encoding UTF8
$modJson = $modJson.Replace('${version}', $version)
Set-Content -LiteralPath $modJsonPath -Value $modJson -Encoding UTF8 -NoNewline

$outJar = Join-Path $libsDir $artifact
if (Test-Path -LiteralPath $outJar) { Remove-Item -LiteralPath $outJar -Force }
& jar --create --file "$outJar" -C "$classesDir" .
if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }

$hash = (Get-FileHash -LiteralPath $outJar -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Host ""
Write-Host "BUILD OK: $outJar ($((Get-Item -LiteralPath $outJar).Length) bytes)"
Write-Host "SHA256:   $hash"
Write-Host ""
Write-Host "Install: copy the jar into $modsDir (Sodium >= 0.9 and Fabric API required)."