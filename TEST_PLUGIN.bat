@echo off
setlocal
cd /d "%~dp0"

echo Running Gielinor Guide automated and privacy checks...
call gradlew.bat check
if errorlevel 1 (
    echo.
    echo The checks failed. Copy the error text, but never include your API key.
    pause
    exit /b 1
)

echo.
echo All automated and privacy checks passed.
pause
