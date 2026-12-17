#!/usr/bin/env bash
# Rebuilds the TEST database "checklist_mgmt" the way the user's existing database looks
# (original schema + original demo data + earlier migrations), then applies the new v2 migration.
# NEVER point this at a real database: it drops and recreates checklist_mgmt.
set -euo pipefail
ORIG=${ORIG:-/mnt/project-files/checklist-app/database}
FIXED=${FIXED:-/mnt/project-files/checklist-app/review/database}
HERE=$(cd "$(dirname "$0")/.." && pwd)
M="sudo mysql"
$M -e "DROP DATABASE IF EXISTS checklist_mgmt; CREATE DATABASE checklist_mgmt CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
$M checklist_mgmt < "$ORIG/schema.sql"
$M checklist_mgmt < "$ORIG/sample_data.sql"
$M checklist_mgmt < "$FIXED/migration_archived_projects_metadata.sql"
$M checklist_mgmt < "$ORIG/migration_employee_id_correction.sql"
for f in "$HERE"/database/migration_v*.sql; do $M checklist_mgmt < "$f"; done
$M -N checklist_mgmt -e "select 'users',count(*) from users union all select 'projects',count(*) from projects union all select 'activity_logs',count(*) from activity_logs"
