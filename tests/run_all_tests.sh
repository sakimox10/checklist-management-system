#!/usr/bin/env bash
# Sandbox/test machine only: runs every test suite against a freshly rebuilt TEST database
# and saves the output in tests/results/. It DROPS and recreates checklist_mgmt via reset_test_db.sh,
# so never run it where checklist_mgmt holds real data.
set -uo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$HERE/results"
cd "$HERE/.." && mvn -q -B clean package -DskipTests || exit 1
bash "$HERE/reset_test_db.sh" >/dev/null 2>&1  # schema first, so the app starts on a current database
bash "$HERE/deploy.sh"
status=0
for t in test_phase_b_users_audit test_phase_cd_projects_checklist test_phase_e_documents test_phase_fg_reviews_reset test_e2e_all_roles test_team_picker test_v3_changes test_v4_fixes test_v5 test_v5_1 test_v5_2; do
  bash "$HERE/reset_test_db.sh" >/dev/null 2>&1
  rm -rf "${UPLOAD_DIR:-/tmp/cms-uploads}"/*
  python3 "$HERE/$t.py" > "$HERE/results/$t.txt" 2>&1 || status=1
  echo "$t: $(grep 'checks passed' "$HERE/results/$t.txt" | tail -1)"
done
exit $status
