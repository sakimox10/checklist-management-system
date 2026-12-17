@echo off
setlocal EnableExtensions EnableDelayedExpansion

set "SCRIPT_DIR=%~dp0"
if "%SCRIPT_DIR:~-1%"=="\" set "SCRIPT_DIR=%SCRIPT_DIR:~0,-1%"
set "APP_NAME=checklist-management-system"
set "URL=http://localhost:8080/%APP_NAME%/login"

echo ==^> Checklist Management System: run (Windows)

REM 1) Resolve Tomcat (TOMCAT_HOME or CATALINA_HOME)
set "TOMCAT_DIR=%TOMCAT_HOME%"
if "%TOMCAT_DIR%"=="" set "TOMCAT_DIR=%CATALINA_HOME%"
if "%TOMCAT_DIR%"=="" (
  echo ERROR: Tomcat location not set.
  echo Set TOMCAT_HOME to your Apache Tomcat 10.1 folder, e.g.:
  echo   setx TOMCAT_HOME "C:\apache-tomcat-10.1.xx"
  echo Then open a new terminal and run run.bat again.
  exit /b 1
)
if not exist "%TOMCAT_DIR%\bin\startup.bat" (
  echo ERROR: Apache Tomcat 10.1 not found at "%TOMCAT_DIR%".
  echo Ensure TOMCAT_HOME points to a Tomcat 10.1 directory containing bin\startup.bat.
  exit /b 1
)
echo Tomcat: %TOMCAT_DIR%

REM 2) Check Java 21
where java >nul 2>nul
if errorlevel 1 (
  echo ERROR: Java is not installed or not on PATH.
  echo Install JDK 21 and set JAVA_HOME / PATH, then retry.
  exit /b 1
)
set "JAVA_OK="
set "JVER="
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JVER=%%~v"
echo %JVER%| findstr /b "21" >nul 2>nul && set "JAVA_OK=1"
if not defined JAVA_OK (
  echo ERROR: Java 21 is required. Detected:
  java -version 2>&1 | findstr /i "version"
  echo Install JDK 21 and ensure it is first on PATH.
  exit /b 1
)
for /f "tokens=*" %%l in ('java -version 2^>^&1 ^| findstr /i "version"') do (echo Java: %%l & goto :java_done)
:java_done

REM 3) Check Maven
where mvn >nul 2>nul
if errorlevel 1 (
  echo ERROR: Maven is not installed or not on PATH.
  echo Install Apache Maven and add its bin folder to PATH, then retry.
  exit /b 1
)
for /f "tokens=*" %%l in ('mvn -v 2^>^&1 ^| findstr /i "Apache Maven"') do (echo Maven: %%l & goto :mvn_done)
:mvn_done

REM 4) Check MySQL client (optional but helpful)
where mysql >nul 2>nul
if errorlevel 1 (
  echo WARN: mysql client not found on PATH. Skipping MySQL client check.
  echo       Ensure MySQL is running and the database is imported before login.
) else (
  echo MySQL client: found
)

REM 5) Build
echo ==^> Building WAR...
cd /d "%SCRIPT_DIR%"
call mvn clean package
if errorlevel 1 (
  echo ERROR: Maven build failed. See output above.
  exit /b 1
)

set "WAR_FILE=%SCRIPT_DIR%\target\%APP_NAME%.war"
if not exist "%WAR_FILE%" (
  echo ERROR: Build succeeded but WAR not found at "%WAR_FILE%".
  exit /b 1
)

REM 6) Detect if Tomcat is already running (port 8080 listener)
set "TOMCAT_RUNNING="
for /f "tokens=5" %%p in ('netstat -ano ^| findstr /R /C:":8080 .*LISTENING"') do (
  set "TOMCAT_RUNNING=1"
)

REM 7) Deploy
echo ==^> Deploying WAR...
if not exist "%TOMCAT_DIR%\webapps" (
  echo ERROR: Tomcat webapps folder not found at "%TOMCAT_DIR%\webapps".
  exit /b 1
)
if exist "%TOMCAT_DIR%\webapps\%APP_NAME%" rmdir /s /q "%TOMCAT_DIR%\webapps\%APP_NAME%"
copy /y "%WAR_FILE%" "%TOMCAT_DIR%\webapps\%APP_NAME%.war" >nul
if errorlevel 1 (
  echo ERROR: Failed to copy WAR to "%TOMCAT_DIR%\webapps".
  exit /b 1
)
echo Deployed to %TOMCAT_DIR%\webapps\%APP_NAME%.war

REM 8) Start Tomcat only if not already running
if defined TOMCAT_RUNNING (
  echo ==^> Tomcat is already running on port 8080 - leaving it running.
  echo ==^> Redeployed WAR; Tomcat will auto-deploy the update.
) else (
  echo ==^> Starting Tomcat...
  set "CATALINA_HOME=%TOMCAT_DIR%"
  set "CATALINA_BASE=%TOMCAT_DIR%"
  call "%TOMCAT_DIR%\bin\startup.bat"
  if errorlevel 1 (
    echo ERROR: Tomcat startup command failed.
    if exist "%TOMCAT_DIR%\logs\catalina.out" (
      echo ---- catalina.out (tail) ----
      powershell -NoProfile -Command "Get-Content -Path '%TOMCAT_DIR%\logs\catalina.out' -Tail 60" 2>nul
    )
    exit /b 1
  )
)

REM 9) Wait for login endpoint (HTTP 200 or 302)
echo ==^> Waiting for application login endpoint...
set "HTTP_CODE=000"
set "READY="
for /l %%i in (1,1,45) do (
  for /f "usebackq delims=" %%c in (`powershell -NoProfile -Command "try { (Invoke-WebRequest -Uri '%URL%' -UseBasicParsing -MaximumRedirection 0 -TimeoutSec 5).StatusCode } catch { if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { '000' } }" 2^>nul`) do set "HTTP_CODE=%%c"
  if "!HTTP_CODE!"=="200" set "READY=1"
  if "!HTTP_CODE!"=="302" set "READY=1"
  if defined READY goto :ready
  timeout /t 2 /nobreak >nul
)

echo ERROR: Application did not become ready at %URL% (last HTTP status: %HTTP_CODE%).
echo Check that MySQL is running and db credentials are set in src\main\resources\db.properties
echo (or DB_URL/DB_USERNAME/DB_PASSWORD environment variables).
if exist "%TOMCAT_DIR%\logs\catalina.out" (
  echo ---- catalina.out (tail) ----
  powershell -NoProfile -Command "Get-Content -Path '%TOMCAT_DIR%\logs\catalina.out' -Tail 80" 2>nul
)
for /f "delims=" %%f in ('dir /b /o-d "%TOMCAT_DIR%\logs\localhost.*.log" 2^>nul') do (
  echo ---- %%f (tail) ----
  powershell -NoProfile -Command "Get-Content -Path '%TOMCAT_DIR%\logs\%%f' -Tail 60" 2>nul
  goto :afterlog
)
:afterlog
exit /b 1

:ready
echo ==^> Application is ready (HTTP %HTTP_CODE%).
start "" "%URL%"
echo ==^> Opened %URL%
exit /b 0
