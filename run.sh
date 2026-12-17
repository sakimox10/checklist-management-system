#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOMCAT_DIR="${TOMCAT_HOME:-$HOME/Downloads/apache-tomcat-10.1.63}"
APP_NAME="checklist-management-system"
URL="http://localhost:8080/${APP_NAME}/login"
CATALINA_PID="$TOMCAT_DIR/bin/catalina.pid"

echo "==> Checklist Management System: run"

# 0) Optional local settings (SMTP, uploads folder, DB overrides). config/local.env is git-ignored.
if [ -f "$SCRIPT_DIR/config/local.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$SCRIPT_DIR/config/local.env"
  set +a
  echo "Loaded settings from config/local.env"
fi

# 1) Check Java 21
if /usr/libexec/java_home -v 21 >/dev/null 2>&1; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
  export PATH="$JAVA_HOME/bin:$PATH"
elif command -v java >/dev/null 2>&1 && java -version 2>&1 | grep -q '"21'; then
  :
else
  echo "ERROR: Java 21 is not available. Install JDK 21 and try again."
  exit 1
fi
echo "Java: $(java -version 2>&1 | head -n 1)"

# 2) Check Maven
if ! command -v mvn >/dev/null 2>&1; then
  echo "ERROR: Maven is not installed or not on PATH."
  exit 1
fi
echo "Maven: $(mvn -v | head -n 1)"

# 3) Check Tomcat 10.1 installation
if [ ! -d "$TOMCAT_DIR" ] || [ ! -x "$TOMCAT_DIR/bin/catalina.sh" ] || [ ! -x "$TOMCAT_DIR/bin/startup.sh" ]; then
  echo "ERROR: Apache Tomcat 10.1 not found at $TOMCAT_DIR"
  echo "Set TOMCAT_HOME to your Tomcat 10.1 directory and re-run."
  exit 1
fi
echo "Tomcat: $TOMCAT_DIR"

is_tomcat_running() {
  if [ -f "$CATALINA_PID" ]; then
    local pid
    pid="$(cat "$CATALINA_PID" 2>/dev/null || true)"
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      return 0
    fi
  fi
  pgrep -f "Dcatalina.base=$TOMCAT_DIR" >/dev/null 2>&1
}

print_tomcat_logs() {
  echo "---- Tomcat log tail ($TOMCAT_DIR/logs/catalina.out) ----"
  tail -n 80 "$TOMCAT_DIR/logs/catalina.out" 2>/dev/null || echo "(catalina.out not found)"
  local localhost_log
  localhost_log="$(ls -1t "$TOMCAT_DIR"/logs/localhost.*.log 2>/dev/null | head -n 1 || true)"
  if [ -n "$localhost_log" ]; then
    echo "---- Tomcat log tail ($localhost_log) ----"
    tail -n 80 "$localhost_log" 2>/dev/null || true
  fi
}

# 4) Build
echo "==> Building WAR..."
cd "$SCRIPT_DIR"
mvn clean package

WAR_FILE="$SCRIPT_DIR/target/${APP_NAME}.war"
if [ ! -f "$WAR_FILE" ]; then
  echo "ERROR: Build succeeded but WAR not found at $WAR_FILE"
  exit 1
fi

TOMCAT_WAS_RUNNING=false
if is_tomcat_running; then
  TOMCAT_WAS_RUNNING=true
  echo "==> Tomcat is already running (leaving it running)."
  echo "    Note: settings in config/local.env only reach Tomcat when it starts. Stop Tomcat and re-run if you changed them."
else
  echo "==> Tomcat is not running."
fi

# 5) Deploy (atomic copy to avoid partial WAR reads / duplicate deployments)
echo "==> Deploying WAR..."
DEPLOY_WAR="$TOMCAT_DIR/webapps/${APP_NAME}.war"
DEPLOY_DIR="$TOMCAT_DIR/webapps/${APP_NAME}"
cp "$WAR_FILE" "${DEPLOY_WAR}.tmp"
# Remove stale exploded dir so Tomcat (running or next start) serves the fresh WAR.
rm -rf "$DEPLOY_DIR"
mv -f "${DEPLOY_WAR}.tmp" "$DEPLOY_WAR"

# 6) Start Tomcat only if stopped (reliable macOS background launch)
if [ "$TOMCAT_WAS_RUNNING" = "false" ]; then
  echo "==> Starting Tomcat..."
  export CATALINA_HOME="$TOMCAT_DIR"
  export CATALINA_BASE="$TOMCAT_DIR"
  export CATALINA_PID
  mkdir -p "$TOMCAT_DIR/logs" "$TOMCAT_DIR/temp"
  START_LOG="$TOMCAT_DIR/logs/startup.launch.log"
  if ! nohup "$TOMCAT_DIR/bin/startup.sh" >"$START_LOG" 2>&1 </dev/null; then
    echo "ERROR: Tomcat startup command failed."
    echo "---- startup launch log ----"
    cat "$START_LOG" 2>/dev/null || true
    print_tomcat_logs
    exit 1
  fi
  echo "Tomcat launch command issued (see $START_LOG)."
else
  echo "==> Deploying updated WAR to running Tomcat (auto-deploy will pick it up)."
fi

# 7) Wait for login endpoint (HTTP 200 or 302 only)
echo "==> Waiting for application login endpoint..."
HTTP_CODE=""
for i in $(seq 1 45); do
  HTTP_CODE="$(curl -s -o /dev/null -w "%{http_code}" -m 5 "$URL" 2>/dev/null || echo "000")"
  if [ "$HTTP_CODE" = "200" ] || [ "$HTTP_CODE" = "302" ]; then
    echo "==> Application is ready (HTTP $HTTP_CODE)."
    open -a Safari "$URL" >/dev/null 2>&1 || open "$URL"
    echo "==> Opened $URL"
    exit 0
  fi
  sleep 2
done

echo "ERROR: Application did not become ready at $URL (last HTTP status: ${HTTP_CODE:-unknown})."
if [ "$TOMCAT_WAS_RUNNING" = "false" ] && ! is_tomcat_running; then
  echo "ERROR: Tomcat process is not running after startup attempt."
fi
print_tomcat_logs
exit 1
