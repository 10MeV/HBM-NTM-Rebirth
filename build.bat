@echo off
setlocal

cd /d "%~dp0"
chcp 65001 >nul

set "HBM_JDK_HOME=D:\jdk\21"
if exist "%HBM_JDK_HOME%\bin\java.exe" (
    set "JAVA_HOME=%HBM_JDK_HOME%"
    goto java_ready
)

echo ERROR: Required JDK 21 was not found at %HBM_JDK_HOME%.
echo Install Temurin JDK 21 there, then run this script again.
pause
exit /b 1

:java_ready
set "PATH=%JAVA_HOME%\bin;%PATH%"

set "HBM_JDK17_HOME=D:\jdk\17"
if not exist "%HBM_JDK17_HOME%\bin\java.exe" (
    echo ERROR: Required JDK 17 toolchain was not found at %HBM_JDK17_HOME%.
    echo ForgeGradle needs JDK 17 to generate the Minecraft 1.20.1 userdev artifacts.
    pause
    exit /b 1
)
set "ORG_GRADLE_PROJECT_org.gradle.java.installations.paths=D:/jdk/17,D:/jdk/21"

set "HBM_GRADLE_NETWORK=--offline"
set "HBM_RELEASE_NETWORK="
if "%~1"=="" goto args_ready
if /i "%~1"=="-Online" (
    set "HBM_GRADLE_NETWORK="
    set "HBM_RELEASE_NETWORK=-Online"
    shift
    goto verify_args
)
if /i "%~1"=="--online" (
    set "HBM_GRADLE_NETWORK="
    set "HBM_RELEASE_NETWORK=-Online"
    shift
    goto verify_args
)
goto invalid_args

:verify_args
if not "%~1"=="" goto invalid_args
goto args_ready

:invalid_args
echo ERROR: Unknown argument: %~1
echo Usage: build.bat [-Online]
exit /b 64

:args_ready

set "HBM_PROXY_PORT="
for /f "usebackq delims=" %%P in (`powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\resolve-gradle-proxy.ps1"`) do set "HBM_PROXY_PORT=%%P"
if not defined HBM_PROXY_PORT (
    echo ERROR: No usable local HTTPS-capable Gradle proxy was found.
    echo Start the proxy on 127.0.0.1:7890 or its local fallback port, then retry.
    pause
    exit /b 1
)

set "HBM_BUILD_JAVA_OPTS=-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=%HBM_PROXY_PORT% -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=%HBM_PROXY_PORT% -Dnet.minecraftforge.gradle.check.certs=false"
if defined JAVA_OPTS (
    set "JAVA_OPTS=%JAVA_OPTS% %HBM_BUILD_JAVA_OPTS%"
) else (
    set "JAVA_OPTS=%HBM_BUILD_JAVA_OPTS%"
)
if defined GRADLE_OPTS (
    set "GRADLE_OPTS=%GRADLE_OPTS% %HBM_BUILD_JAVA_OPTS%"
) else (
    set "GRADLE_OPTS=%HBM_BUILD_JAVA_OPTS%"
)

echo Building HBM NTM Forge 1.20.1 mod...
echo Project: %CD%
echo Gradle runtime Java: %JAVA_HOME%
echo ForgeGradle Java 17 toolchain: %HBM_JDK17_HOME%
echo Proxy: 127.0.0.1:%HBM_PROXY_PORT%
if defined HBM_GRADLE_NETWORK (
    echo Gradle network mode: offline ^(cached dependencies^)
) else (
    echo Gradle network mode: online through proxy
)
echo.

powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\build-release.ps1" %HBM_RELEASE_NETWORK%
set "EXIT_CODE=%ERRORLEVEL%"

echo.
if "%EXIT_CODE%"=="0" (
    echo Build completed successfully.
    echo Production output directory: %CD%\build\release
    echo Use the verified JAR in that directory. Development and audit classes are excluded.
) else (
    echo Build failed with exit code %EXIT_CODE%.
)

pause
exit /b %EXIT_CODE%
