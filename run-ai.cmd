@echo off
setlocal
rem Starts the Oni AI chat server (port 8083) on Windows.
rem   run-ai.cmd          build and start the AI server
rem   run-ai.cmd import   first collect welfare policy data (needs PUBLIC_DATA_SERVICE_KEY), then start
rem Keys are read from backend\.env.rag (copy backend\rag.env.example; never commit it).
set "REMIND_ROOT=%~dp0"
set "REMIND_ROOT=%REMIND_ROOT:~0,-1%"
rem Build into backend\build\ai. Inside a OneDrive folder, build outside it: OneDrive can block Gradle from cleaning build folders.
for /f "usebackq delims=" %%d in (`powershell -NoProfile -Command "$r=$env:REMIND_ROOT; if ($r -match '\\OneDrive') { $k=[BitConverter]::ToString([Security.Cryptography.SHA256]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes($r.ToLowerInvariant()))).Replace('-','').Substring(0,12); $env:LOCALAPPDATA + '\remind-build\' + $k + '\ai' } else { $r + '\backend\build\ai' }"`) do set "REMIND_BUILD=%%d"
set "REMIND_JAR=%REMIND_BUILD%\libs\remind-backend-0.0.1-SNAPSHOT.jar"
cd /d "%REMIND_ROOT%\backend"
if not exist ".env.rag" (
  echo backend\.env.rag is missing. Copy backend\rag.env.example to backend\.env.rag and enter GEMINI_API_KEY.
  pause
  exit /b 1
)
echo Building the AI server. Build folder: %REMIND_BUILD%
call "%REMIND_ROOT%\backend\gradlew.bat" --gradle-user-home "%REMIND_ROOT%\.gradle-user" bootJar "-PbuildDirOverride=%REMIND_BUILD%"
if errorlevel 1 (
  echo.
  echo AI server build failed. Copy the error message above for help.
  pause
  exit /b 1
)
if /i "%~1"=="import" (
  echo Collecting welfare policy data from the public data API...
  java -jar "%REMIND_JAR%" --spring.profiles.active=rag,rag-local,rag-import --spring.main.web-application-type=none
  if errorlevel 1 echo Policy import failed. Starting with the data already saved.
)
rem Allow the chat screen on this PC and on other devices over any Wi-Fi/LAN:
rem rag.private-network-ports accepts screens opened from private-network addresses (192.168.x, 172.16-31.x, 10.x) on these ports only.
echo Starting the AI server on http://127.0.0.1:8083
echo Chat screen: http://127.0.0.1:5180/#/chat  or  http://THIS-PC-WIFI-ADDRESS:5180/#/chat  (5173 for npm run dev)
echo Leave this terminal open. Press Ctrl+C to stop.
java -jar "%REMIND_JAR%" --spring.profiles.active=rag,rag-local "--rag.allowed-origins=http://localhost:5180,http://127.0.0.1:5180,http://localhost:5173,http://127.0.0.1:5173" --rag.private-network-ports=5180,5173
if errorlevel 1 (
  echo.
  echo AI server stopped with an error. Copy the error message above for help.
  pause
)
