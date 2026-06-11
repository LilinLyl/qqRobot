param(
    [string]$OutputDir
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$SourceDir = Join-Path $ProjectRoot "launcher\src\main\java"
$BuildDir = Join-Path $ProjectRoot "launcher\build"
$ClassesDir = Join-Path $BuildDir "classes"

function Get-JdkMajorVersion {
    param(
        [Parameter(Mandatory = $true)]
        [string]$JavaHome
    )

    $release = Join-Path $JavaHome "release"
    if (-not (Test-Path -LiteralPath $release)) {
        return $null
    }

    $line = Get-Content -LiteralPath $release -ErrorAction SilentlyContinue |
        Where-Object { $_ -like "JAVA_VERSION=*" } |
        Select-Object -First 1
    if (-not $line) {
        return $null
    }

    $version = ($line -replace '^JAVA_VERSION=', '').Trim('"')
    if ($version -like "1.*") {
        $parts = $version.Split(".")
        if ($parts.Count -ge 2) {
            return [int]$parts[1]
        }
    }

    $match = [regex]::Match($version, "^\d+")
    if ($match.Success) {
        return [int]$match.Value
    }
    return $null
}

function Find-Jdk {
    param(
        [Parameter(Mandatory = $true)]
        [int]$MinimumMajor
    )

    if ($env:JAVA_HOME) {
        $javaHomeJavac = Join-Path $env:JAVA_HOME "bin\javac.exe"
        $javaHomeJar = Join-Path $env:JAVA_HOME "bin\jar.exe"
        $javaHomeMajor = Get-JdkMajorVersion -JavaHome $env:JAVA_HOME
        if ((Test-Path -LiteralPath $javaHomeJavac) -and
            (Test-Path -LiteralPath $javaHomeJar) -and
            $javaHomeMajor -and
            $javaHomeMajor -ge $MinimumMajor) {
            return [pscustomobject]@{
                Home = (Resolve-Path -LiteralPath $env:JAVA_HOME).Path
                Major = $javaHomeMajor
            }
        }
    }

    $candidates = New-Object System.Collections.Generic.List[string]
    $roots = @(
        (Join-Path $env:USERPROFILE ".jdks"),
        "C:\Program Files\Java",
        "C:\Program Files\Eclipse Adoptium",
        "C:\Program Files\Microsoft"
    )

    foreach ($root in $roots) {
        if (-not (Test-Path -LiteralPath $root)) {
            continue
        }
        $candidates.Add($root)
        Get-ChildItem -LiteralPath $root -Directory -ErrorAction SilentlyContinue |
            ForEach-Object { $candidates.Add($_.FullName) }
    }

    $valid = foreach ($candidate in ($candidates | Select-Object -Unique)) {
        $javac = Join-Path $candidate "bin\javac.exe"
        $jar = Join-Path $candidate "bin\jar.exe"
        if ((Test-Path -LiteralPath $javac) -and (Test-Path -LiteralPath $jar)) {
            $major = Get-JdkMajorVersion -JavaHome $candidate
            if ($major -and $major -ge $MinimumMajor) {
                [pscustomobject]@{
                    Home = (Resolve-Path -LiteralPath $candidate).Path
                    Major = $major
                }
            }
        }
    }

    $selected = $valid | Sort-Object Major, Home -Descending | Select-Object -First 1
    if (-not $selected) {
        throw "No JDK $MinimumMajor+ found. Install JDK 21 or set JAVA_HOME to a valid JDK directory."
    }
    return $selected
}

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

$jdk = Find-Jdk -MinimumMajor 8
$env:JAVA_HOME = $jdk.Home
$javac = Join-Path $jdk.Home "bin\javac.exe"
$jar = Join-Path $jdk.Home "bin\jar.exe"
Write-Host "Using JAVA_HOME: $($jdk.Home)"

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
