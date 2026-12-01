@echo off
setlocal
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 -cp "lib\jaylib-6.2.0-0.jar" -d out src\game\*.java
if errorlevel 1 (echo BUILD FAILED & exit /b 1)
echo BUILD SUCCESSFUL - Jaylib 6.2.0 classes compiled.
exit /b 0
