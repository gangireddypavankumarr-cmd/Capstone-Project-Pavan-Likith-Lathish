@echo off
echo ============================================
echo   Rebuilding Farmer-Aware Android App
echo ============================================
echo.

echo [1/3] Cleaning previous build...
call gradlew.bat clean
if errorlevel 1 (
    echo ERROR: Clean failed!
    pause
    exit /b 1
)
echo Clean completed successfully!
echo.

echo [2/3] Building debug APK...
call gradlew.bat assembleDebug
if errorlevel 1 (
    echo ERROR: Build failed!
    pause
    exit /b 1
)
echo Build completed successfully!
echo.

echo [3/3] APK Location:
echo app\build\outputs\apk\debug\app-debug.apk
echo.

echo ============================================
echo   BUILD SUCCESSFUL!
echo ============================================
echo.
echo Next steps:
echo 1. Install the APK on your device/emulator
echo 2. Or run: gradlew.bat installDebug
echo.
pause
