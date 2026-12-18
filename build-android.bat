@echo off
setlocal
if exist "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
)
echo Building Android VPlay APK...
call "%~dp0gradlew.bat" :app:assembleDebug --console=plain
if errorlevel 1 (
    echo Build failed.
    endlocal
    exit /b 1
)
echo.
echo APK location: %~dp0app\build\outputs\apk\debug\app-debug.apk
endlocal
