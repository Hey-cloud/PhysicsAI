@echo off
setlocal
cd /d "%~dp0.."
set "ADB=%CD%\.tools\sdk\platform-tools\adb.exe"
if not exist "%ADB%" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
set "SERIAL=emulator-5562"
"%ADB%" -s %SERIAL% emu avd name | findstr /x "PhysicsAI30" >nul
if errorlevel 1 (
    echo Start the disposable PhysicsAI30 AVD on port 5562 first.
    exit /b 1
)
"%ADB%" -s %SERIAL% install -r app\build\outputs\apk\debug\app-debug.apk || exit /b 1
"%ADB%" -s %SERIAL% install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk || exit /b 1
set "REPORT=app\build\reports\emulator-test.txt"
if not exist app\build\reports mkdir app\build\reports
"%ADB%" -s %SERIAL% shell am instrument -w -r org.physicsai.lab.test/androidx.test.runner.AndroidJUnitRunner > "%REPORT%"
if errorlevel 1 exit /b 1
type "%REPORT%"
findstr /c:"INSTRUMENTATION_STATUS_CODE: -" "%REPORT%" >nul && exit /b 1
findstr /r /c:"OK ([0-9][0-9]* test" "%REPORT%" >nul || exit /b 1
exit /b 0
