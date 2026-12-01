@echo off
setlocal
cd /d "%~dp0"
if not exist out mkdir out
echo [1/2] Compiling SPACE WARS...
javac -encoding UTF-8 -cp "lib\jaylib-6.2.0-0.jar" -d out src\game\*.java
if errorlevel 1 (
  echo.
  echo BUILD FAILED. Check the Java errors above.
  pause
  exit /b 1
)
echo [2/2] Starting SPACE WARS...
java -cp "out;lib\jaylib-6.2.0-0.jar" game.Main
if errorlevel 1 (
  echo.
  echo GAME EXITED WITH AN ERROR. Check the terminal output above.
  pause
)
endlocal
