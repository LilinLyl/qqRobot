@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
title QQ Robot - OneKey Start

:: ===== Auto-elevate to admin =====
net session >nul 2>&1
if %errorlevel% neq 0 (
    echo Requesting administrator privileges...
    powershell -Command "Start-Process '%~f0' -Verb runAs"
    exit /b
)

:: ===== Paths =====
set "PROJECT_ROOT=%~dp0"
set "NAPCAT_ROOT=%PROJECT_ROOT%NapCat.Shell.Windows.OneKey"
set "NAPCAT_SHELL=%NAPCAT_ROOT%\NapCat.44498.Shell"
set "NAPCAT_APP=%NAPCAT_SHELL%\versions\9.9.26-44498\resources\app\napcat"

echo ============================================
echo    QQ Mahjong Robot - OneKey Start
echo ============================================
echo.

:: ===== 1. Check if NapCat already running =====
powershell -NoProfile -Command "try { $tcp = New-Object Net.Sockets.TcpClient; $tcp.Connect('127.0.0.1', 3001); $tcp.Close(); exit 0 } catch { exit 1 }" >nul 2>&1
if %errorlevel% equ 0 (
    echo [1/3] NapCatQQ already running, skip
    goto :START_WATCHDOG
)

echo [1/3] Starting NapCatQQ...

:: NapCat env vars
set "NAPCAT_PATCH_PACKAGE=%NAPCAT_APP%\qqnt.json"
set "NAPCAT_LOAD_PATH=%NAPCAT_APP%\loadNapCat.js"
set "NAPCAT_INJECT_PATH=%NAPCAT_APP%\NapCatWinBootHook.dll"
set "NAPCAT_LAUNCHER_PATH=%NAPCAT_APP%\NapCatWinBootMain.exe"
set "NAPCAT_MAIN_PATH=%NAPCAT_APP%\napcat.mjs"

:: Generate load script
set "NAPCAT_MAIN_URL=%NAPCAT_MAIN_PATH:\=/%"
echo (async () =^> {await import("file:///%NAPCAT_MAIN_URL%")})() > "%NAPCAT_LOAD_PATH%"

:: Launch NapCat
start "NapCat" cmd /c "chcp 65001 >nul && cd /d "%NAPCAT_SHELL%" && "%NAPCAT_LAUNCHER_PATH%" "%NAPCAT_SHELL%\QQ.exe" "%NAPCAT_INJECT_PATH%" 730658428"
echo   Waiting for NapCatQQ...

:: Wait for WebSocket port 3001
set /a COUNT=0
:WAIT_WS
set /a COUNT+=1
timeout /t 3 /nobreak >nul
powershell -NoProfile -Command "try { $tcp = New-Object Net.Sockets.TcpClient; $tcp.Connect('127.0.0.1', 3001); $tcp.Close(); exit 0 } catch { exit 1 }" >nul 2>&1
if %errorlevel% equ 0 goto :NAPCAT_READY
if !COUNT! lss 40 goto :WAIT_WS
echo   WARNING: NapCatQQ not ready after 2min, continue anyway...

:NAPCAT_READY
echo   NapCatQQ ready

:: ===== 2. Start Watchdog =====
:START_WATCHDOG
echo [2/3] Starting Watchdog...

powershell -NoProfile -Command "try { $tcp = New-Object Net.Sockets.TcpClient; $tcp.Connect('127.0.0.1', 6099); $tcp.Close(); exit 0 } catch { exit 1 }" >nul 2>&1
if %errorlevel% equ 0 (
    echo   Watchdog already running, skip
) else (
    start "NapCat-Watchdog" cmd /c "chcp 65001 >nul && powershell -ExecutionPolicy Bypass -File "%NAPCAT_ROOT%\watchdog.ps1""
    echo   Watchdog started
)

:: ===== 3. Start Backend =====
echo [3/3] Starting Backend...

set "JAR_FILE=%PROJECT_ROOT%target\qq-robot-1.0.0.jar"
if not exist "%JAR_FILE%" (
    echo   ERROR: jar not found: %JAR_FILE%
    echo   Please run: mvnw clean package -DskipTests
    pause
    exit /b 1
)

start "QQRobot-Backend" cmd /c "chcp 65001 >nul && java -jar "%JAR_FILE%""

echo.
echo ============================================
echo    All services started!
echo    NapCat   : QQ window
echo    Watchdog : "NapCat-Watchdog" window
echo    Backend  : "QQRobot-Backend" window
echo ============================================
echo.
echo You can close this window now.
pause
