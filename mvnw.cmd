@echo off
setlocal

if "%JAVA_HOME%"=="" (
    if exist "%USERPROFILE%\.jdks\ms-21.0.11\bin\java.exe" (
        set "JAVA_HOME=%USERPROFILE%\.jdks\ms-21.0.11"
    ) else if exist "C:\Program Files\Java\jdk-21.0.11\bin\java.exe" (
        set "JAVA_HOME=C:\Program Files\Java\jdk-21.0.11"
    ) else if exist "%USERPROFILE%\.jdks\ms-11.0.30\bin\java.exe" (
        set "JAVA_HOME=%USERPROFILE%\.jdks\ms-11.0.30"
    )
)

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo ERROR: JAVA_HOME not found: %JAVA_HOME%
    exit /b 1
)

set "PATH=%JAVA_HOME%\bin;%PATH%"

set "BASE_DIR=%~dp0"
if "%BASE_DIR:~-1%"=="\" set "BASE_DIR=%BASE_DIR:~0,-1%"
set "wrapperJar=%BASE_DIR%\.mvn\wrapper\maven-wrapper.jar"

if not exist "%wrapperJar%" (
    echo ERROR: maven-wrapper.jar not found: %wrapperJar%
    exit /b 1
)

java -Dmaven.multiModuleProjectDirectory="%BASE_DIR%" -cp "%wrapperJar%" org.apache.maven.wrapper.MavenWrapperMain %*
