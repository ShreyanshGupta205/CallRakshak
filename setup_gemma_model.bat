@echo off
REM ============================================
REM SCAM SHIELD - Gemma Model Setup Script
REM ============================================
REM Two options for including the Gemma 2B model:
REM
REM OPTION 1: Bundle in App (Recommended for Hackathon)
REM   1. Download from Kaggle (link below)
REM   2. Rename to: gemma-2b-it-cpu-int4.bin
REM   3. Copy to: gemma_model\src\main\assets\
REM   4. Build: gradlew bundleRelease
REM
REM OPTION 2: Push to Device (Quick Testing)
REM   1. Download from Kaggle (link below)
REM   2. Rename to: gemma-2b-it-cpu-int4.bin
REM   3. Place in this folder
REM   4. Run this script
REM
REM Download Gemma 2B INT4:
REM https://www.kaggle.com/models/google/gemma/tfLite/gemma-2b-it-cpu-int4
REM ============================================

echo.
echo ========================================
echo   SCAM SHIELD - AI Model Setup
echo ========================================
echo.

REM Check if model file exists
if not exist "gemma-2b-it-cpu-int4.bin" (
    echo ERROR: Model file not found!
    echo.
    echo Please download the Gemma 2B model:
    echo   1. Go to: https://www.kaggle.com/models/google/gemma/tfLite/gemma-2b-it-cpu-int4
    echo   2. Download the model file
    echo   3. Rename it to: gemma-2b-it-cpu-int4.bin
    echo   4. Place it in this folder
    echo   5. Run this script again
    echo.
    pause
    exit /b 1
)

echo Found model file: gemma-2b-it-cpu-int4.bin
echo.

REM Check for ADB
where adb >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo ERROR: ADB not found in PATH!
    echo.
    echo Please ensure Android SDK platform-tools is in your PATH
    echo Or run from Android Studio terminal
    echo.
    pause
    exit /b 1
)

echo Checking device connection...
adb devices | findstr /r "device$" >nul
if %ERRORLEVEL% neq 0 (
    echo ERROR: No Android device connected!
    echo.
    echo Please:
    echo   1. Enable USB debugging on your phone
    echo   2. Connect via USB
    echo   3. Accept the debugging prompt on your phone
    echo   4. Run this script again
    echo.
    pause
    exit /b 1
)

echo Device connected!
echo.
echo Pushing model to device... (this may take 2-5 minutes)
echo.

REM Create the directory if it doesn't exist
adb shell mkdir -p /data/local/tmp/scamshield

REM Push to temporary location first (more reliable)
adb push "gemma-2b-it-cpu-int4.bin" /data/local/tmp/scamshield/

if %ERRORLEVEL% neq 0 (
    echo ERROR: Failed to push model file!
    pause
    exit /b 1
)

echo.
echo Model pushed to temp storage.
echo.
echo Now copying to app storage...

REM Run-as to copy to app's files directory
adb shell "run-as com.scamshield.app cp /data/local/tmp/scamshield/gemma-2b-it-cpu-int4.bin /data/data/com.scamshield.app/files/"

if %ERRORLEVEL% neq 0 (
    echo.
    echo NOTE: Direct copy failed - this is normal if the app hasn't been opened yet.
    echo.
    echo Alternative: The model is in /data/local/tmp/scamshield/
    echo The app will also check this location.
    echo.
)

echo.
echo ========================================
echo   SETUP COMPLETE!
echo ========================================
echo.
echo The Gemma 2B model has been installed.
echo.
echo Next steps:
echo   1. Open Scam Shield app
echo   2. Go to Settings to verify "Model Installed" status
echo   3. Make a test call to verify AI detection
echo.
echo For demo: Try saying these scam phrases:
echo   - "This is the IRS, you owe back taxes"
echo   - "Your computer has a virus, I'm from Microsoft"
echo   - "Send payment via gift card immediately"
echo.
pause
