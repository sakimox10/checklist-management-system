#!/usr/bin/env bash
# Sandbox only: redeploy the WAR on the local Tomcat with test settings.
set -euo pipefail
T=/tmp/tc/apache-tomcat-10.1.34
HERE=$(cd "$(dirname "$0")/.." && pwd)
$T/bin/shutdown.sh >/dev/null 2>&1 || true; sleep 4; pkill -f catalina || true; sleep 1
rm -rf $T/webapps/checklist-management-system*
cp "$HERE/target/checklist-management-system.war" $T/webapps/
export DB_URL=${DB_URL:-'jdbc:mysql://localhost:3306/checklist_mgmt?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'}
export DB_USERNAME=app DB_PASSWORD=apppass UPLOAD_DIR=/tmp/cms-uploads
export AI_ENABLED=${AI_ENABLED:-} WHISPER_COMMAND=${WHISPER_COMMAND:-} WHISPER_MODEL=${WHISPER_MODEL:-} OLLAMA_URL=${OLLAMA_URL:-} OLLAMA_MODEL=${OLLAMA_MODEL:-} CALL_MAX_MB=${CALL_MAX_MB:-}
export SMTP_HOST=${SMTP_HOST:-} SMTP_PORT=${SMTP_PORT:-} SMTP_FROM=${SMTP_FROM:-} SMTP_STARTTLS=${SMTP_STARTTLS:-} SMTP_AUTH=${SMTP_AUTH:-} APP_BASE_URL=${APP_BASE_URL:-}
export CATALINA_OPTS="-Duser.timezone=${TEST_TZ:-Asia/Kolkata}"  # like the user's Mac: Java and MySQL both on India time
$T/bin/startup.sh >/dev/null
for i in $(seq 1 30); do sleep 1; c=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/checklist-management-system/login || true); [ "$c" = 200 ] && break; done
echo "login page: $c"
