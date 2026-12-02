# Build a runnable mod jar WITHOUT Gradle/NeoForge downloads.
#
# Why: this machine cannot reach maven.neoforged.net, so ModDevGradle cannot run.
# NeoForge 1.20.5+ runs mods with Mojang official names, and our sources are compiled
# against the same names (build/_inspect/mc/neoforge-21.1.242-merged.jar), so a plain
# javac output + resources + expanded neoforge.mods.toml is a valid mod jar.
#
# Usage:
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\dev\build-jar.ps1
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\dev\build-jar.ps1 -DeployPath "D:\...\mods"
#
# -Deploy copies the jar into the test pack's mods folder (see $TestPackMods).

param(
    [string]$DeployPath = "",
    [switch]$SkipCompile
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$javaHome = 'D:\Java\zulu21.42.19-ca-jdk21.0.7-win_x64'
$javac = Join-Path $javaHome 'bin\javac.exe'
$jartool = Join-Path $javaHome 'bin\jar.exe'


# ---- 1. compile (clean output first) ----
$classes = Join-Path $root 'build\classes-check'
if (-not $SkipCompile) {
    if (Test-Path $classes) { Remove-Item -Recurse -Force $classes }
    & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'check-compile.ps1')
    if ($LASTEXITCODE -ne 0) { throw "compile failed" }
}
if (-not (Test-Path $classes)) { throw "no compiled classes; run without -SkipCompile first" }

# ---- 2. read gradle.properties (UTF-8! PS 5.1 Get-Content defaults to ANSI and can swallow newlines in CJK comments) ----
$props = @{}
[System.IO.File]::ReadAllLines((Join-Path $root 'gradle.properties'), [System.Text.Encoding]::UTF8) | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z0-9_.]+)\s*=\s*(.*)$') { $props[$Matches[1]] = $Matches[2].Trim() }
}

# ---- 3. stage ----
$stage = Join-Path $root 'build\jar-stage'
if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
New-Item -ItemType Directory -Force -Path $stage | Out-Null
Copy-Item "$classes\*" $stage -Recurse -Force
Copy-Item (Join-Path $root 'src\main\resources\*') $stage -Recurse -Force

# expand templates/META-INF/neoforge.mods.toml
$toml = [System.IO.File]::ReadAllText((Join-Path $root 'src\main\templates\META-INF\neoforge.mods.toml'))
foreach ($k in $props.Keys) { $toml = $toml.Replace('${' + $k + '}', $props[$k]) }
New-Item -ItemType Directory -Force -Path (Join-Path $stage 'META-INF') | Out-Null
[System.IO.File]::WriteAllText((Join-Path $stage 'META-INF\neoforge.mods.toml'), $toml, (New-Object System.Text.UTF8Encoding($false)))

# ---- 4. jar ----
$outDir = Join-Path $root 'build\libs'
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$jarPath = Join-Path $outDir ("dragon_golems-" + $props['mod_version'] + ".jar")
if (Test-Path $jarPath) { Remove-Item -Force $jarPath }
Push-Location $stage
& $jartool cf $jarPath .
Pop-Location
Write-Host ("jar: " + $jarPath)

# ---- 5. optional deploy ----
if ($DeployPath) {
    if (-not (Test-Path $DeployPath)) { throw "mods folder not found: $DeployPath" }
    Copy-Item $jarPath $DeployPath -Force
    Write-Host ("deployed to: " + $DeployPath)
}
