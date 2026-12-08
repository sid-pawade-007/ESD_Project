#!/usr/bin/env bash
set +x +v
set -euo pipefail
umask 077

fail() {
    printf '%s\n' "$1" >&2
    exit 1
}

project_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
script_dir="$project_dir/scripts"
env_file="$project_dir/.env"
report="$script_dir/mysql-provision.log"

admin_mysql=(sudo mysql --no-defaults --no-login-paths --protocol=SOCKET --user=root
    --connect-timeout=5 --batch --skip-column-names)
tables=(Departments Employees Employee_Salary)
grant_identity='`academic_erp_app`@`127.0.0.1`'

app_mysql() {
    mysql --defaults-file=<(printf '[client]\npassword="%s"\n' "$client_password") \
        --no-login-paths --protocol=TCP --host=127.0.0.1 --port=3306 --user=academic_erp_app \
        --ssl-mode=REQUIRED --connect-timeout=5 --batch --skip-column-names "$@"
}

expected_grants() {
    printf 'GRANT USAGE ON *.* TO %s\n' "$grant_identity"
    for table in "${tables[@]}"; do
        printf 'GRANT SELECT ON `academic_erp`.`%s` TO %s\n' "$table" "$grant_identity"
    done
}

if (( $# != 0 )); then
    fail "Usage: $0"
fi
(( EUID != 0 )) || fail 'Run this script as your normal user. It prompts for sudo only for MySQL administration.'
[[ -t 0 ]] || fail 'Run this script in your local terminal for the administrator and password prompts.'

if [[ -z ${JAVA_HOME:-} || ! -x $JAVA_HOME/bin/javac ]] \
    || [[ ! $("$JAVA_HOME/bin/javac" -version) =~ ^javac\ 21(\.|$) ]]; then
    javac_path=$(command -v javac) || fail 'Java 21 and javac are required to start the backend.'
    JAVA_HOME=$(dirname -- "$(dirname -- "$(readlink -f -- "$javac_path")")")
fi
[[ $("$JAVA_HOME/bin/javac" -version) =~ ^javac\ 21(\.|$) ]] || fail 'Select JDK 21 before running provisioning.'
export JAVA_HOME

if [[ -f $env_file ]]; then
    set -a
    # The project uses a private, shell-formatted .env for local configuration.
    source "$env_file" >/dev/null 2>&1 || fail 'The private .env could not be loaded as shell assignments.'
    set +a
    set +x +v
else
    (set -C; cat "$project_dir/.env.example" >"$env_file")
    printf '%s\n' 'Created a private .env from the project template.'
fi
unset ERP_DB_PASSWORD

exec 9>"$script_dir/mysql-provision-lock.log"
flock -n 9 || fail 'Another provisioning run is using this project.'

sudo -v
schema_exists=$("${admin_mysql[@]}" --execute="SELECT COUNT(*) FROM information_schema.SCHEMATA
    WHERE CAST(SCHEMA_NAME AS BINARY) = 'academic_erp';")
table_count=$("${admin_mysql[@]}" --execute="SELECT COUNT(*) FROM information_schema.TABLES
    WHERE CAST(TABLE_SCHEMA AS BINARY) = 'academic_erp';")
account_exists=$("${admin_mysql[@]}" --execute="SELECT COUNT(*) FROM mysql.user
    WHERE User = 'academic_erp_app' AND Host = '127.0.0.1';")
[[ $("${admin_mysql[@]}" --execute='SELECT @@lower_case_table_names;') != 1 ]] \
    || fail 'This server lowercases table names. The project requires the UML table names as written.'
[[ -z $("${admin_mysql[@]}" --execute='SELECT @@GLOBAL.mandatory_roles;') ]] \
    || fail 'This server assigns mandatory MySQL roles. Review the effective privileges before provisioning.'

if [[ $schema_exists == 1 && $table_count == 0 ]]; then
    schema_defaults=$("${admin_mysql[@]}" --execute="SELECT DEFAULT_CHARACTER_SET_NAME, DEFAULT_COLLATION_NAME
        FROM information_schema.SCHEMATA WHERE CAST(SCHEMA_NAME AS BINARY) = 'academic_erp';")
    [[ $schema_defaults == $'utf8mb4\tutf8mb4_0900_ai_ci' ]] \
        || fail 'The existing empty academic_erp schema has a different character set or collation.'
fi

seed_needed=0
if [[ $schema_exists == 1 && $table_count != 0 ]]; then
    "$script_dir/verify-mysql-schema.sh" --schema-only \
        || fail 'The existing academic_erp schema differs. Inspect it before retrying.'
    sample_presence=$("${admin_mysql[@]}" --database=academic_erp --execute='SELECT
        EXISTS(SELECT 1 FROM Departments), EXISTS(SELECT 1 FROM Employees), EXISTS(SELECT 1 FROM Employee_Salary);')
    if [[ $sample_presence == $'0\t0\t0' ]]; then
        seed_needed=1
    else
        "$script_dir/verify-mysql-schema.sh" \
            || fail 'Existing academic_erp data differs from the fixture. It was left in place.'
    fi
fi

unset db_password password_confirmation client_password sql_password account_error
if [[ $account_exists == 1 ]]; then
    IFS= read -r -s -p 'Existing academic_erp_app password: ' db_password
    printf '\n'
else
    [[ $("${admin_mysql[@]}" --execute='SELECT @@GLOBAL.log_raw;') == 0 ]] \
        || fail 'MySQL raw statement logging is enabled. Review its settings before creating the password.'
    IFS= read -r -s -p 'Choose a password for academic_erp_app: ' db_password
    printf '\n'
    IFS= read -r -s -p 'Confirm the password: ' password_confirmation
    printf '\n'
    [[ $db_password == "$password_confirmation" ]] || fail 'The two passwords differ.'
    unset password_confirmation
fi

[[ -n $db_password && ! $db_password =~ [[:cntrl:]] ]] || fail 'Use a non-empty, single-line password with printable characters.'
client_password=${db_password//\\/\\\\}
client_password=${client_password//\"/\\\"}

if [[ $account_exists == 1 ]]; then
    matched_account=$(app_mysql --execute='SELECT CURRENT_USER();')
    [[ $matched_account == academic_erp_app@127.0.0.1 ]] || fail 'The TCP connection matched a different MySQL account.'
    current_grants=$("${admin_mysql[@]}" --execute="SHOW GRANTS FOR 'academic_erp_app'@'127.0.0.1';")
    additional_grants=$(comm -23 <(printf '%s\n' "$current_grants" | LC_ALL=C sort) \
        <(expected_grants | LC_ALL=C sort))
    [[ -z $additional_grants ]] || fail 'The existing MySQL account has other grants. Review those grants before retrying.'
fi

if [[ $schema_exists == 0 ]]; then
    "${admin_mysql[@]}" --execute='CREATE DATABASE academic_erp CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;'
    printf '%s\n' 'Created the academic_erp schema.'
fi
if [[ $table_count == 0 ]]; then
    for stage in create alter; do
        "${admin_mysql[@]}" --database=academic_erp <"$project_dir/database/${stage}_academic_erp.sql"
    done
    seed_needed=1
fi
if [[ $seed_needed == 1 ]]; then
    "${admin_mysql[@]}" --database=academic_erp <"$project_dir/database/insert_academic_erp.sql"
    "$script_dir/verify-mysql-schema.sh"
fi

if [[ $account_exists == 0 ]]; then
    # Quote SQL apostrophes and keep backslashes literal in the administrator session.
    sql_password=${db_password//\'/\'\'}
    if ! account_error=$(
        printf "SET SESSION sql_mode = 'NO_BACKSLASH_ESCAPES';\nCREATE USER 'academic_erp_app'@'127.0.0.1' IDENTIFIED BY '%s';\n" "$sql_password" \
            | "${admin_mysql[@]}" --binary-mode --default-character-set=utf8mb4 2>&1 >/dev/null
    ); then
        if [[ $account_error =~ ERROR[[:space:]]+([0-9]+) ]]; then
            fail "MySQL rejected application account creation (error ${BASH_REMATCH[1]})."
        fi
        fail 'MySQL rejected application account creation.'
    fi
    unset sql_password account_error
fi

for table in "${tables[@]}"; do
    printf "GRANT SELECT ON \`academic_erp\`.\`%s\` TO 'academic_erp_app'@'127.0.0.1';\n" "$table"
done | "${admin_mysql[@]}"

current_grants=$(app_mysql --execute='SHOW GRANTS;')
if ! diff -q <(printf '%s\n' "$current_grants" | LC_ALL=C sort) <(expected_grants | LC_ALL=C sort) >/dev/null; then
    fail 'The application account grants differ from the expected three table-level SELECT grants.'
fi

read_check=$(app_mysql --database=academic_erp --execute='SELECT CURRENT_USER(), DATABASE();
    SELECT 1 FROM Departments LIMIT 0;
    SELECT 1 FROM Employees LIMIT 0;
    SELECT 1 FROM Employee_Salary LIMIT 0;')
[[ $read_check == $'academic_erp_app@127.0.0.1\tacademic_erp' ]] || fail 'The TCP and table-read check did not match the local account.'
unset client_password

{
    printf '%s\n' 'Schema and synthetic fixture verified.'
    printf '%s\n' 'Application account verified with three table-level SELECT grants.'
    printf '%s\n' 'TCP authentication and reads verified on 127.0.0.1:3306.'
} | tee "$report"

export ERP_DB_URL='jdbc:mysql://127.0.0.1:3306/academic_erp' ERP_DB_USERNAME=academic_erp_app
export ERP_DB_PASSWORD="$db_password"
unset db_password
unset SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD

exec 9>&-
cd -- "$project_dir/backend"
printf '%s\n' 'Starting Spring Boot with Hibernate schema validation. Press Ctrl+C to stop the backend.'
exec ./mvnw spring-boot:run \
    '-Dspring-boot.run.arguments=--spring.jpa.hibernate.ddl-auto=validate --spring.sql.init.mode=never'
