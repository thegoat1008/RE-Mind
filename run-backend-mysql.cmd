@echo off
setlocal
set "REMIND_ROOT=%~dp0"
set "REMIND_ROOT=%REMIND_ROOT:~0,-1%"
rem Build into backend\build. Inside a OneDrive folder, build outside it (same rule as start-community.ps1 and run-ai.cmd): OneDrive can block Gradle from cleaning build folders.
for /f "usebackq delims=" %%d in (`powershell -NoProfile -Command "$r=$env:REMIND_ROOT; if ($r -match '\\OneDrive') { $k=[BitConverter]::ToString([Security.Cryptography.SHA256]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes($r.ToLowerInvariant()))).Replace('-','').Substring(0,12); $env:LOCALAPPDATA + '\remind-build\' + $k + '\backend' } else { $r + '\backend\build' }"`) do set "REMIND_BUILD=%%d"
cd /d "%REMIND_ROOT%\backend"
echo Starting the RE:MIND backend with local MySQL.
echo Build folder: %REMIND_BUILD%
echo Signup mail sender settings (this PC only): http://127.0.0.1:5180/mail-settings.html
echo Leave this terminal open. Press Ctrl+C to stop.
call "%REMIND_ROOT%\backend\gradlew.bat" --gradle-user-home "%REMIND_ROOT%\.gradle-user" bootRun "-PbuildDirOverride=%REMIND_BUILD%" --args="--spring.profiles.active=community-mysql"
if errorlevel 1 (
  echo.
  echo Backend startup failed. Copy the error message above for help.
  pause
)
