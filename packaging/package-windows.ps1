param(
    [string]$Version = "1.0.0",
    [string]$PackageType = "exe",
    [string]$BackendJar,
    [switch]$VerboseJpackage
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Resolve-Path (Join-Path $PSScriptRoot "..")

function Find-Executable {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Name,
        [string[]]$CandidateRoots = @()
    )

    if ($env:JAVA_HOME) {
        $javaHomeCandidate = Join-Path $env:JAVA_HOME "bin\$Name"
        if (Test-Path -LiteralPath $javaHomeCandidate) {
            return $javaHomeCandidate
        }
    }

    $pathCommand = Get-Command $Name -ErrorAction SilentlyContinue
    if ($pathCommand) {
        return $pathCommand.Source
    }

    foreach ($root in $CandidateRoots) {
        if (-not (Test-Path -LiteralPath $root)) {
            continue
        }
        $found = Get-ChildItem -Path $root -Recurse -Filter $Name -ErrorAction SilentlyContinue |
            Select-Object -First 1 -ExpandProperty FullName
        if ($found) {
            return $found
        }
    }

    return $null
}

function Test-WixAvailable {
    $wixRoots = @(
        "C:\Program Files (x86)\WiX Toolset v3.14",
        "C:\Program Files (x86)\WiX Toolset v3.11",
        "C:\Program Files (x86)\WiX Toolset v3.10",
        "C:\Program Files\WiX Toolset v3.14",
        "C:\Program Files\WiX Toolset v3.11",
        "C:\Program Files\WiX Toolset v3.10"
    )
    $candle = Find-Executable -Name "candle.exe" -CandidateRoots $wixRoots
    $light = Find-Executable -Name "light.exe" -CandidateRoots $wixRoots
    return ($candle -and $light)
}

if ([string]::IsNullOrWhiteSpace($BackendJar)) {
    $BackendJar = Join-Path $ProjectRoot "target\qq-robot-1.0.0.jar"
}

if (-not (Test-Path -LiteralPath $BackendJar)) {
    throw "Backend jar not found: $BackendJar. Build it before packaging."
}

$DistDir = Join-Path $ProjectRoot "dist"
$LauncherOut = Join-Path $DistDir "launcher"
$InputDir = Join-Path $DistDir "jpackage-input"
$InstallerDir = Join-Path $DistDir "installer"

& (Join-Path $ProjectRoot "launcher\build-launcher.ps1") -OutputDir $LauncherOut

if (Test-Path -LiteralPath $InputDir) {
    Remove-Item -LiteralPath $InputDir -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $InputDir | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $InputDir "backend") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $InputDir "napcat") | Out-Null
New-Item -ItemType Directory -Force -Path $InstallerDir | Out-Null

if ($PackageType -eq "app-image") {
    $AppImageDir = Join-Path $InstallerDir "QQRobot"
    if (Test-Path -LiteralPath $AppImageDir) {
        Remove-Item -LiteralPath $AppImageDir -Recurse -Force
    }
} else {
    $PackageOutput = Join-Path $InstallerDir "QQRobot-$Version.$PackageType"
    if (Test-Path -LiteralPath $PackageOutput) {
        Remove-Item -LiteralPath $PackageOutput -Force
    }
}

Copy-Item -LiteralPath (Join-Path $LauncherOut "qq-robot-launcher.jar") -Destination $InputDir -Force
Copy-Item -LiteralPath $BackendJar -Destination (Join-Path $InputDir "backend\qq-robot-1.0.0.jar") -Force

$NapCatZip = Join-Path $ProjectRoot "NapCat.Shell.Windows.OneKey.zip"
if (Test-Path -LiteralPath $NapCatZip) {
    Copy-Item -LiteralPath $NapCatZip -Destination (Join-Path $InputDir "napcat\NapCat.Shell.Windows.OneKey.zip") -Force
} else {
    Write-Warning "NapCat.Shell.Windows.OneKey.zip not found. The installer will not include bundled NapCat."
}

$jpackage = Find-Executable -Name "jpackage.exe" -CandidateRoots @(
    (Join-Path $env:USERPROFILE ".jdks"),
    "C:\Program Files\Java",
    "C:\Program Files\Eclipse Adoptium",
    "C:\Program Files\Microsoft"
)

if (-not $jpackage) {
    throw @"
jpackage.exe was not found.

The launcher jar and jpackage input directory are ready, but Windows installer packaging needs JDK 14+ with jpackage.

Options:
1. Install JDK 21 and set JAVA_HOME to the JDK directory.
2. Temporarily run: `$env:JAVA_HOME="C:\Users\Administrator\.jdks\ms-21.0.11"
3. Add the JDK bin directory to PATH.
4. For a runnable folder instead of an installer, run: .\package-windows.ps1 -PackageType app-image
"@
}

Write-Host "Using jpackage: $jpackage"

if (($PackageType -eq "exe" -or $PackageType -eq "msi") -and -not (Test-WixAvailable)) {
    throw @"
jpackage was found: $jpackage
But package type '$PackageType' needs WiX Toolset 3.x on Windows.
Missing required WiX tools: candle.exe and light.exe.

Options:
1. Install WiX Toolset 3.x and add its bin directory to PATH.
2. Open a new PowerShell window, then run: .\package-windows.ps1
3. For a runnable folder instead of an installer, run: .\package-windows.ps1 -PackageType app-image

Note: app-image is not an installer. It is useful for verifying the packaged app first.
"@
}

$jpackageArgs = @(
    "--type", $PackageType,
    "--name", "QQRobot",
    "--app-version", $Version,
    "--vendor", "qqRobot",
    "--description", "QQ Mahjong robot launcher with NapCat integration",
    "--input", $InputDir,
    "--main-jar", "qq-robot-launcher.jar",
    "--main-class", "com.qqrobot.launcher.QqRobotLauncher",
    "--dest", $InstallerDir,
    "--java-options", "-Dfile.encoding=UTF-8"
)

if ($PackageType -eq "exe" -or $PackageType -eq "msi") {
    $jpackageArgs += @("--win-menu", "--win-shortcut")
}

if ($VerboseJpackage) {
    $jpackageArgs += @("--verbose")
}

& $jpackage @jpackageArgs

if ($LASTEXITCODE -ne 0) {
    throw "jpackage failed with exit code $LASTEXITCODE"
}

Write-Host "Installer output directory: $InstallerDir"
