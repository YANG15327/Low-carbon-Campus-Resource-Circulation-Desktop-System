@echo off
chcp 65001 >nul
setlocal EnableExtensions
cd /d "%~dp0"

set "JAVA_EXE="

rem Prefer a JDK 17+ in common locations (Java 8 is too old for this jar)
for /d %%D in ("%ProgramFiles%\Java\jdk-17*") do call :try "%%~fD\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Java\jdk-21*") do call :try "%%~fD\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-17*") do call :try "%%~fD\bin\java.exe"
for /d %%D in ("%LOCALAPPDATA%\Programs\Eclipse Adoptium\jdk-17*") do call :try "%%~fD\bin\java.exe"
for /d %%D in ("D:\Java\jdk-17*") do call :try "%%~fD\bin\java.exe"
for /d %%D in ("C:\Java\jdk-17*") do call :try "%%~fD\bin\java.exe"

if defined JAVA_HOME call :try "%JAVA_HOME%\bin\java.exe"

if not defined JAVA_EXE (
  for /f "delims=" %%J in ('where java 2^>nul') do (
    if not defined JAVA_EXE set "JAVA_EXE=%%J"
  )
)

if not defined JAVA_EXE goto nojava

set "JAVA_MAJOR="
set "VER_FILE=%TEMP%\campus_java_version.txt"
"%JAVA_EXE%" -XshowSettings:properties -version > "%VER_FILE%" 2>&1
for /f "tokens=3" %%V in ('type "%VER_FILE%" ^| findstr /i "java.specification.version"') do set "JAVA_MAJOR=%%V"
del "%VER_FILE%" >nul 2>nul

if not defined JAVA_MAJOR goto oldjava
for /f "tokens=1 delims=." %%M in ("%JAVA_MAJOR%") do set "JAVA_MAJOR=%%M"
if not defined JAVA_MAJOR goto oldjava
if %JAVA_MAJOR% LSS 17 goto oldjava

echo Starting Campus Recycle (Resource Loop) ...
echo Using Java: %JAVA_EXE%
"%JAVA_EXE%" -jar campus-recycle.jar %*
set "EXIT_CODE=%ERRORLEVEL%"
if not "%EXIT_CODE%"=="0" pause
exit /b %EXIT_CODE%

:try
if exist "%~1" if not defined JAVA_EXE set "JAVA_EXE=%~1"
exit /b 0

:nojava
echo [ERROR] Java was not found.
echo Please install JDK/JRE 17 or newer: https://adoptium.net/
pause
exit /b 1

:oldjava
echo [ERROR] Java 17 or newer is required by this application.
if defined JAVA_EXE echo Current java: %JAVA_EXE%
echo Detected Java version: %JAVA_MAJOR%
echo Please install JDK/JRE 17 or newer, or set JAVA_HOME to a JDK 17+.
pause
exit /b 1