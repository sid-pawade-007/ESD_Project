-- Run after alter_academic_erp.sql. All employee and salary data is synthetic.
-- EMP001 and EMP002 are intended demo fixtures for USER and ADMIN respectively.
-- Actual Google account matching and the ADMIN allowlist are configured separately.
START TRANSACTION;

INSERT INTO Departments (department_id, name, capacity) VALUES
    (1, 'Academic Services', 15),
    (2, 'Human Resources', 10),
    (3, 'Library Services', 8);

INSERT INTO Employees (employee_id, first_name, last_name, email, title, department) VALUES
    ('EMP001', 'Asha', 'Sample', 'asha.employee@example.com', 'Academic Coordinator', 1),
    ('EMP002', 'Dev', 'Sample', 'dev.admin@example.com', 'HR Officer', 2),
    ('EMP003', 'Meera', 'Example', 'meera.employee@example.com', 'Library Assistant', 3);

INSERT INTO Employee_Salary (id, employee_id, payment_date, amount, description) VALUES
    (1, 'EMP001', '2025-12-29', 48250.00, 'December disbursement'),
    (2, 'EMP001', '2026-01-30', 48500.00, 'January disbursement'),
    (3, 'EMP001', '2026-10-30', 50000.00, 'October disbursement'),
    (4, 'EMP001', '2026-11-27', 50000.00, 'November disbursement'),
    (5, 'EMP001', '2026-11-27', 1250.75, 'Supplemental disbursement'),
    (6, 'EMP002', '2026-10-30', 57000.00, 'October disbursement'),
    (7, 'EMP002', '2026-11-27', 57000.00, 'November disbursement');

COMMIT;
