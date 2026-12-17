@echo off
setlocal
cd /d "%~dp0"
if exist "%CD%\.tools\jdk\bin\javac.exe" set "JAVA_HOME=%CD%\.tools\jdk"
if exist "%CD%\.tools\sdk\platforms\android-35" (
    set "ANDROID_HOME=%CD%\.tools\sdk"
    set "ANDROID_USER_HOME=%CD%\.tools\android"
    set "GRADLE_USER_HOME=%CD%\.tools\gradle-home"
)
if "%~1"=="" (
    call gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug
) else (
    call gradlew.bat %*
)
exit /b %ERRORLEVEL%
