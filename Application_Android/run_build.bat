@echo off
cd /d "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android"
echo Current dir: %CD%
echo Starting Gradle build...
"c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android\gradlew.bat" assembleDebug > "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android\build_new.log" 2>&1
if %errorlevel%==0 (
    echo BUILD_SUCCESS >> "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android\build_new.log"
    echo.
    echo ===========================
    echo   BUILD SUCCEEDED!
    echo ===========================
) else (
    echo BUILD_FAILED >> "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android\build_new.log"
    echo.
    echo ===========================
    echo   BUILD FAILED - check build_new.log
    echo ===========================
)
