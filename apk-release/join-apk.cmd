@echo off
setlocal
cd /d "%~dp0"

if exist "DominantBoosterApp-1.7.apk" del "DominantBoosterApp-1.7.apk"

copy /b DominantBoosterApp-1.7.apk.part* DominantBoosterApp-1.7.apk >nul
if errorlevel 1 (
    echo Failed to join the .part files.
    pause
    exit /b 1
)

echo.
echo Joined into DominantBoosterApp-1.7.apk
echo SHA256 (expected 89d9475116de26b3f0958e908f6833b7cb859ad894c79d952a8bc8a1c4c734cb):
certutil -hashfile "DominantBoosterApp-1.7.apk" SHA256 | findstr /v ":"
echo.
pause
