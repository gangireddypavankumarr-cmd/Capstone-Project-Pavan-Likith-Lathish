@echo off
cd /d "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android"
echo Current dir: %CD%
gradlew.bat assembleDebug > "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android\build_new.log" 2>&1
if %errorlevel%==0 (
    echo BUILD_SUCCESS >> "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android\build_new.log"
) else (
    echo BUILD_FAILED >> "c:\Users\gangi\OneDrive\Desktop\Capstone Project\Application_Android\build_new.log"
)
echo Done.
