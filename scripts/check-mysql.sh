#!/usr/bin/env bash
set -euo pipefail
umask 077

if (( $# > 1 )) || [[ $# == 1 && ${1:-} != --verify-app-login ]]; then
    printf 'Usage: %s [--verify-app-login]\n' "$0" >&2
    exit 2
fi

script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
report="$script_dir/mysql-inspection.log"
pending_report=$(mktemp "$script_dir/mysql-inspection.XXXXXX.log")
trap 'rm -f -- "$pending_report"' EXIT

# Use the local MySQL administrator through the Unix socket. Every SQL statement is read-only.
{
    cat <<'SQL'
SELECT 'SERVER', VERSION(), @@port, @@lower_case_table_names;
SQL
    cat -- "$script_dir/mysql-schema-metadata.sql"
    cat <<'SQL'
SELECT 'ACCOUNT', User, Host, plugin, account_locked, password_expired
FROM mysql.user
WHERE User = 'academic_erp_app'
ORDER BY Host;

SELECT 'SCHEMA_GRANT', GRANTEE, PRIVILEGE_TYPE, IS_GRANTABLE
FROM information_schema.SCHEMA_PRIVILEGES
WHERE BINARY TABLE_SCHEMA = 'academic_erp'
  AND SUBSTRING_INDEX(GRANTEE, '@', 1) = QUOTE('academic_erp_app')
ORDER BY GRANTEE, PRIVILEGE_TYPE;
SQL
} | sudo mysql --no-defaults --no-login-paths --protocol=SOCKET --user=root \
    --batch --skip-column-names >"$pending_report"

if [[ ${1:-} != --verify-app-login ]]; then
    printf 'APP_TCP\tUNTESTED\n' >>"$pending_report"
elif ! grep -q $'^SCHEMA\t' "$pending_report" || ! grep -q $'^ACCOUNT\t' "$pending_report"; then
    printf 'APP_TCP\tSKIPPED_MISSING_SCHEMA_OR_ACCOUNT\n' >>"$pending_report"
elif ! mysql --no-defaults --no-login-paths --protocol=TCP --host=127.0.0.1 --port=3306 \
    --user=academic_erp_app --password --database=academic_erp --connect-timeout=5 \
    --batch --skip-column-names --execute="SELECT 'APP_TCP', 'VERIFIED', CURRENT_USER(), DATABASE();" \
    >>"$pending_report"; then
    printf 'APP_TCP\tFAILED\n' >>"$pending_report"
fi

mv -- "$pending_report" "$report"
awk -F '\t' '
    $1 == "SCHEMA" { schema = 1 }
    $1 == "ACCOUNT" { accounts = accounts " " $2 "@" $3 }
    $1 == "TABLE" && $3 == "BASE TABLE" { tables[$2] = 1 }
    $1 == "APP_TCP" { tcp = $2 }
    END {
        print "academic_erp:", (schema ? "present" : "missing")
        print "academic_erp_app:", (accounts ? substr(accounts, 2) : "missing")
        print "Departments:", (tables["Departments"] ? "present" : "missing")
        print "Employees:", (tables["Employees"] ? "present" : "missing")
        print "Employee_Salary:", (tables["Employee_Salary"] ? "present" : "missing")
        print "Application TCP login:", tcp
    }
' "$report"
printf 'Read-only metadata saved to %s\n' "$report"
