@echo off
setlocal
if not defined JAVA_HOME set "JAVA_HOME=%APPDATA%\PrismLauncher\java\java-runtime-epsilon"
call "%~dp0gradlew.bat" -p "%~dp0." hotReload %*
exit /b %ERRORLEVEL%
