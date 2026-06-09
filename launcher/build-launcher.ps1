param(
    [string]$OutputDir
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$SourceDir = Join-Path $ProjectRoot "launcher\src\main\java"
$BuildDir = Join-Path $ProjectRoot "launcher\build"
$ClassesDir = Join-Path $BuildDir "classes"

if ([string]::IsNullOrWhiteSpace($OutputDir)) {
    $OutputDir = Join-Path $BuildDir "libs"
}

if (Test-Path -LiteralPath $ClassesDir) {
    Remove-Item -LiteralPath $ClassesDir -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $ClassesDir | Out-Null
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

$sources = @(Get-ChildItem -Path $SourceDir -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName)
if (-not $sources -or $sources.Count -eq 0) {
    throw "No launcher Java source files found under $SourceDir"
}

$javac = "javac"
$jar = "jar"
if ($env:JAVA_HOME) {
    $javaHomeJavac = Join-Path $env:JAVA_HOME "bin\javac.exe"
    $javaHomeJar = Join-Path $env:JAVA_HOME "bin\jar.exe"
    if (Test-Path -LiteralPath $javaHomeJavac) {
        $javac = $javaHomeJavac
    }
    if (Test-Path -LiteralPath $javaHomeJar) {
        $jar = $javaHomeJar
    }
}

& $javac -encoding UTF-8 -d $ClassesDir $sources
if ($LASTEXITCODE -ne 0) {
    throw "javac failed with exit code $LASTEXITCODE"
}

$LauncherJar = Join-Path $OutputDir "qq-robot-launcher.jar"
if (Test-Path -LiteralPath $LauncherJar) {
    Remove-Item -LiteralPath $LauncherJar -Force
}

& $jar cfe $LauncherJar com.qqrobot.launcher.QqRobotLauncher -C $ClassesDir .
if ($LASTEXITCODE -ne 0) {
    throw "jar failed with exit code $LASTEXITCODE"
}

Write-Host "Launcher jar created: $LauncherJar"
