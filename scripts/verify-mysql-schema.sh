#!/usr/bin/env bash
set -euo pipefail

if (( $# > 1 )) || [[ $# == 1 && ${1:-} != --schema-only ]]; then
    printf 'Usage: %s [--schema-only]\n' "$0" >&2
    exit 2
fi

script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
mysql_admin=(sudo mysql --no-defaults --no-login-paths --protocol=SOCKET --user=root
    --batch --skip-column-names)

expected_metadata() {
    tr '|' '\t' <<'SCHEMA'
SCHEMA|academic_erp|utf8mb4|utf8mb4_0900_ai_ci
TABLE|Departments|BASE TABLE|InnoDB|utf8mb4_0900_ai_ci
TABLE|Employees|BASE TABLE|InnoDB|utf8mb4_0900_ai_ci
TABLE|Employee_Salary|BASE TABLE|InnoDB|utf8mb4_0900_ai_ci
COLUMN|Departments|1|department_id|int|NO||auto_increment|1
COLUMN|Departments|2|name|varchar(100)|NO|utf8mb4_0900_ai_ci||1
COLUMN|Departments|3|capacity|int|NO|||1
COLUMN|Employees|1|employee_id|varchar(20)|NO|utf8mb4_0900_ai_ci||1
COLUMN|Employees|2|first_name|varchar(100)|NO|utf8mb4_0900_ai_ci||1
COLUMN|Employees|3|last_name|varchar(100)|NO|utf8mb4_0900_ai_ci||1
COLUMN|Employees|4|email|varchar(254)|NO|utf8mb4_0900_as_ci||1
COLUMN|Employees|5|title|varchar(100)|NO|utf8mb4_0900_ai_ci||1
COLUMN|Employees|6|photograph_path|varchar(255)|YES|utf8mb4_0900_ai_ci||1
COLUMN|Employees|7|department|int|NO|||1
COLUMN|Employee_Salary|1|id|bigint|NO||auto_increment|1
COLUMN|Employee_Salary|2|employee_id|varchar(20)|NO|utf8mb4_0900_ai_ci||1
COLUMN|Employee_Salary|3|payment_date|date|NO|||1
COLUMN|Employee_Salary|4|amount|decimal(12,2)|NO|||1
COLUMN|Employee_Salary|5|description|varchar(500)|YES|utf8mb4_0900_ai_ci||1
INDEX|Departments|PRIMARY|0|1|department_id|0|A|BTREE|YES|1
INDEX|Employees|PRIMARY|0|1|employee_id|0|A|BTREE|YES|1
INDEX|Employees|idx_employees_department|1|1|department|0|A|BTREE|YES|1
INDEX|Employees|uq_employees_email|0|1|email|0|A|BTREE|YES|1
INDEX|Employee_Salary|PRIMARY|0|1|id|0|A|BTREE|YES|1
INDEX|Employee_Salary|idx_salary_employee_date_id|1|1|employee_id|0|A|BTREE|YES|1
INDEX|Employee_Salary|idx_salary_employee_date_id|1|2|payment_date|0|A|BTREE|YES|1
INDEX|Employee_Salary|idx_salary_employee_date_id|1|3|id|0|A|BTREE|YES|1
FOREIGN_KEY|Employees|fk_employees_department|department|academic_erp|Departments|department_id|RESTRICT|RESTRICT
FOREIGN_KEY|Employee_Salary|fk_salary_employee|employee_id|academic_erp|Employees|employee_id|RESTRICT|RESTRICT
CHECK|Employee_Salary|chk_salary_amount_positive|YES|1
SCHEMA
}

if ! metadata=$("${mysql_admin[@]}" < "$script_dir/mysql-schema-metadata.sql"); then
    printf 'Could not read the academic_erp schema metadata.\n' >&2
    exit 1
fi

if ! diff -u --label 'Expected SQL schema' --label 'Installed MySQL schema' \
    <(expected_metadata | LC_ALL=C sort) \
    <(printf '%s\n' "$metadata" | sed '/^$/d' | LC_ALL=C sort); then
    printf 'The academic_erp schema differs from the project SQL.\n' >&2
    exit 1
fi

printf 'academic_erp schema matches the project SQL and JPA mappings.\n'
if [[ ${1:-} == --schema-only ]]; then
    exit 0
fi

# Compare the full synthetic fixture in SQL and return only a pass flag per table.
if ! seed=$("${mysql_admin[@]}" --database=academic_erp <<'SQL'
SELECT 'Departments', COUNT(*) = 3 AND COALESCE(SUM(
       (department_id, CAST(name AS BINARY), capacity) IN (
           (1, 'Academic Services', 15), (2, 'Human Resources', 10), (3, 'Library Services', 8)
       )), 0) = 3
FROM Departments;

SELECT 'Employees', COUNT(*) = 3 AND COALESCE(SUM(
       photograph_path IS NULL AND
       (CAST(employee_id AS BINARY), CAST(first_name AS BINARY), CAST(last_name AS BINARY),
        CAST(email AS BINARY), CAST(title AS BINARY), department) IN (
           ('EMP001', 'Asha', 'Sample', 'asha.employee@example.com', 'Academic Coordinator', 1),
           ('EMP002', 'Dev', 'Sample', 'dev.admin@example.com', 'HR Officer', 2),
           ('EMP003', 'Meera', 'Example', 'meera.employee@example.com', 'Library Assistant', 3)
       )), 0) = 3
FROM Employees;

SELECT 'Employee_Salary', COUNT(*) = 7 AND COALESCE(SUM(
       (id, CAST(employee_id AS BINARY), payment_date, amount, CAST(description AS BINARY)) IN (
           (1, 'EMP001', DATE '2025-12-29', 48250.00, 'December disbursement'),
           (2, 'EMP001', DATE '2026-01-30', 48500.00, 'January disbursement'),
           (3, 'EMP001', DATE '2026-10-30', 50000.00, 'October disbursement'),
           (4, 'EMP001', DATE '2026-11-27', 50000.00, 'November disbursement'),
           (5, 'EMP001', DATE '2026-11-27', 1250.75, 'Supplemental disbursement'),
           (6, 'EMP002', DATE '2026-10-30', 57000.00, 'October disbursement'),
           (7, 'EMP002', DATE '2026-11-27', 57000.00, 'November disbursement')
       )), 0) = 7
FROM Employee_Salary;
SQL
); then
    printf 'Could not verify the academic_erp synthetic fixture.\n' >&2
    exit 1
fi

if [[ $seed != $'Departments\t1\nEmployees\t1\nEmployee_Salary\t1' ]]; then
    printf 'The academic_erp synthetic fixture differs from database/insert_academic_erp.sql.\n' >&2
    printf '%s\n' "$seed" | awk -F '\t' '$2 != 1 { print "Seed mismatch in " $1 "." }' >&2
    exit 1
fi

printf 'Synthetic fixture verified: 3 departments, 3 employees and 7 salary payments.\n'
