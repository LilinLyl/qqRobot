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
        $javaHomePackage = Join-Path $env:JAVA_HOME "bin\jpackage.exe"
        $javaHomeMajor = Get-JdkMajorVersion -JavaHome $env:JAVA_HOME
        if ((Test-Path -LiteralPath $javaHomePackage) -and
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
        $jpackage = Join-Path $candidate "bin\jpackage.exe"
        if (Test-Path -LiteralPath $jpackage) {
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
        throw "No JDK $MinimumMajor+ with jpackage.exe found. Install JDK 21 or set JAVA_HOME to a valid JDK directory."
    }
    return $selected
}

$jdk = Find-Jdk -MinimumMajor 21
$env:JAVA_HOME = $jdk.Home
$jpackage = Join-Path $jdk.Home "bin\jpackage.exe"
Write-Host "Using JAVA_HOME: $($jdk.Home)"
Write-Host "Using jpackage: $jpackage"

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
