@echo off
setlocal
cd /d "%~dp0"

echo Launching the RuneLite development client with Gielinor Guide...
echo Keep this window open while RuneLite is running.
call gradlew.bat run
if errorlevel 1 (
    echo.
    echo RuneLite did not start successfully. Copy the error text, but never include your API key.
    pause
    exit /b 1
)
