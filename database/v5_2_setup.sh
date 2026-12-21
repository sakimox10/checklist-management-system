#!/usr/bin/env bash
# Checklist Management System v5.2: one-time database steps on YOUR computer (macOS / Linux / Git Bash).
#
#   bash database/v5_2_setup.sh                 back up, fix old archive times, load the demo data
#   bash database/v5_2_setup.sh --remove-demo   back up, then remove the demo data again
#
# 1. Saves a backup of checklist_mgmt to old-zips/db-backup-<date-time>.sql (old-zips/ is git-ignored).
# 2. Runs database/fix_v5_2_old_archive_times.sql (safe to run again; it only fixes once).
# 3. Copies the sample PDFs from database/demo_files/ into your UPLOAD_DIR (config/local.env, default ~/checklist-uploads).
# 4. Runs database/demo_data.sql (only adds rows; does nothing if the demo is already there).
# It asks for your MySQL password once. The password is kept in a temporary file only you can read,
# and that file is deleted when the script ends.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
DB=checklist_mgmt

command -v mysql >/dev/null 2>&1 || { echo "mysql command not found. Start MySQL and make sure 'mysql' works in Terminal."; exit 1; }

read -r -p "MySQL user [root]: " MYSQL_USER
MYSQL_USER=${MYSQL_USER:-root}
read -r -s -p "MySQL password for $MYSQL_USER: " MYSQL_PASS
echo

CNF="$(mktemp)"
chmod 600 "$CNF"
trap 'rm -f "$CNF"' EXIT
esc() { printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e 's/"/\\"/g'; }
printf '[client]\nuser="%s"\npassword="%s"\n' "$(esc "$MYSQL_USER")" "$(esc "$MYSQL_PASS")" > "$CNF"
unset MYSQL_PASS

mysql --defaults-extra-file="$CNF" -e "SELECT 1 FROM $DB.users LIMIT 1" >/dev/null || { echo "Could not open the $DB database with that login."; exit 1; }

mkdir -p old-zips
BACKUP="old-zips/db-backup-$(date +%Y%m%d-%H%M%S).sql"
echo "==> Backing up $DB to $BACKUP"
mysqldump --defaults-extra-file="$CNF" --single-transaction --routines "$DB" > "$BACKUP"
echo "    done ($(wc -c < "$BACKUP" | tr -d ' ') bytes)"

if [ "${1:-}" = "--remove-demo" ]; then
  echo "==> Removing the demo data"
  mysql --defaults-extra-file="$CNF" "$DB" < database/demo_data_remove.sql
  exit 0
fi

echo "==> Fixing archive times of projects archived before v4"
mysql --defaults-extra-file="$CNF" "$DB" < database/fix_v5_2_old_archive_times.sql

UPLOAD_DIR_SETTING="$( (set -a; [ -f config/local.env ] && . config/local.env >/dev/null 2>&1; printf '%s' "${UPLOAD_DIR:-}") )"
UP="${UPLOAD_DIR_SETTING:-$HOME/checklist-uploads}"
echo "==> Copying sample PDFs to $UP"
mkdir -p "$UP"
for f in database/demo_files/*.pdf; do
  [ -e "$UP/$(basename "$f")" ] || cp "$f" "$UP/"
done

echo "==> Loading the demo data"
mysql --defaults-extra-file="$CNF" "$DB" < database/demo_data.sql
echo
echo "Done. Log in with any demo account (README, 'Demo data'); the password is Demo@2026."
echo "If something looks wrong, put the backup back with:  mysql -u $MYSQL_USER -p $DB < $BACKUP"
