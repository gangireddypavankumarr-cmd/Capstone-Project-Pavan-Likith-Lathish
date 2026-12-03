@echo off
COLOR 0A
echo.
echo ============================================
echo   FARMERAWARE UI TRANSFORMATION BUILD
echo ============================================
echo.
echo   This will rebuild your app with the NEW:
echo   - Vibrant color scheme
echo   - Glossy button effects
echo   - Modern card designs
echo   - Enhanced typography
echo   - Gradient backgrounds
echo   - Dynamic crop headers
echo   - Mobile number login support
echo.
echo ============================================
echo.
pause

echo.
echo [Step 1/4] Cleaning previous builds...
echo ============================================
call gradlew.bat clean
if errorlevel 1 (
    COLOR 0C
    echo.
    echo ERROR: Clean failed!
    echo Make sure you're in the Android project directory.
    pause
    exit /b 1
)
COLOR 0A
echo ✓ Clean completed successfully!
echo.

echo [Step 2/4] Syncing Gradle files...
echo ============================================
call gradlew.bat --refresh-dependencies
COLOR 0A
echo ✓ Dependencies refreshed!
echo.

echo [Step 3/4] Building debug APK with new UI...
echo ============================================
echo This may take a few minutes...
call gradlew.bat assembleDebug
if errorlevel 1 (
    COLOR 0C
    echo.
    echo ERROR: Build failed!
    echo Check the error messages above.
    pause
    exit /b 1
)
COLOR 0A
echo ✓ Build completed successfully!
echo.

echo [Step 4/4] Installing on device...
echo ============================================
echo Make sure your device/emulator is connected...
call gradlew.bat installDebug
if errorlevel 1 (
    COLOR 0E
    echo.
    echo WARNING: Auto-install failed.
    echo You can manually install the APK from:
    echo app\build\outputs\apk\debug\app-debug.apk
    echo.
) else (
    COLOR 0A
    echo ✓ App installed successfully!
)

echo.
echo ============================================
echo   BUILD COMPLETE!
echo ============================================
echo.
echo   What to expect in the NEW UI:
echo   ✓ Vibrant electric green colors
echo   ✓ Glossy gradient buttons
echo   ✓ Modern rounded cards (20dp radius)
echo   ✓ Enhanced shadows and depth
echo   ✓ Larger, bolder text
echo   ✓ Gradient backgrounds
echo   ✓ Dynamic crop-specific headers
echo   ✓ Emoji integration
echo   ✓ Mobile number login support
echo.
echo   APK Location:
echo   app\build\outputs\apk\debug\app-debug.apk
echo.
echo   Test these features:
echo   1. Login with 10-digit mobile number (6-9 start)
echo   2. Check vibrant splash screen
echo   3. Notice glossy buttons
echo   4. See dynamic maize/soybean/cotton headers
echo.
echo ============================================
echo.
pause
