# Offline compile check (no Gradle, no network).
#
# Compiles src/main/java against:
#   build/_inspect/mc/neoforge-21.1.242-merged.jar   (MC + NeoForge, official names, from ModDevGradle artifacts)
#   build/_inspect/modulargolems-3.1.44.jar
#   build/_inspect/l2library-3.0.9.jar
#   build/_inspect/META-INF/jarjar/*.jar             (jarjar deps of the two jars above)
#
# Usage (Windows PowerShell 5.1 blocks .ps1 by default):
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\dev\check-compile.ps1
#
# The real Gradle build still needs maven.neoforged.net; this script is only a fast dev gate.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$javaHome = 'D:\Java\zulu21.42.19-ca-jdk21.0.7-win_x64'
$javac = Join-Path $javaHome 'bin\javac.exe'
$inspect = Join-Path $root 'build\_inspect'
$jarjar = Join-Path $inspect 'META-INF\jarjar'

$classpath = @(
    # MC + NeoForge (official names), copied from a working ModDevGradle project
    (Join-Path $inspect 'mc\neoforge-21.1.242-merged.jar'),
    # FML / bus / slf4j / joml / guava ... (runtime libraries of the installed NeoForge, wildcard-expanded by javac)
    (Join-Path $inspect 'lib\*'),
    # 目标整合包（BeLoong 1.3.2-fix）里的 MG 3.2.1 + l2library 3.0.8 及其 jarjar 依赖
    (Join-Path $inspect 'deps\*')
)
foreach ($p in $classpath) {
    if ($p -like '*\*') { continue }   # javac expands dir/* itself
    if (-not (Test-Path $p)) { throw "missing dependency: $p (see header of dev/check-compile.ps1)" }
}

$srcRoot = Join-Path $root 'src\main\java'
$sources = Get-ChildItem $srcRoot -Recurse -File -Filter *.java | ForEach-Object { $_.FullName }
if (-not $sources -or $sources.Count -eq 0) { throw "no .java files under src/main/java" }

$outDir = Join-Path $root 'build\classes-check'
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

Write-Host ("javac " + $sources.Count + " files ...")
# Pass sources as an argument array (PowerShell quotes them); no argfile, so no BOM/encoding pitfalls.
$env:JAVA_TOOL_OPTIONS = '-Duser.language=en -Duser.country=US'
# Native stderr (javac diagnostics + the JAVA_TOOL_OPTIONS notice) must not become a terminating error;
# merge it so $LASTEXITCODE stays authoritative.
$ErrorActionPreference = 'Continue'
$diag = & $javac -encoding UTF-8 --release 21 -proc:none -Xlint:-options -nowarn -d $outDir -cp ($classpath -join ';') -sourcepath $srcRoot $sources 2>&1 | Out-String
$code = $LASTEXITCODE
$diag = ($diag -split "`r?`n" | Where-Object { $_ -notmatch 'Picked up JAVA_TOOL_OPTIONS' }) -join "`r`n"
if ($diag.Trim()) { Write-Host $diag }
if ($code -ne 0) {
    Write-Host "COMPILE FAILED (exit $code)" -ForegroundColor Red
    exit $code
}
Write-Host "COMPILE OK" -ForegroundColor Green
exit 0
