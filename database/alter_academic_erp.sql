-- Run after create_academic_erp.sql against the same database.
ALTER TABLE Employees
    ADD CONSTRAINT uq_employees_email UNIQUE (email),
    ADD INDEX idx_employees_department (department),
    ADD CONSTRAINT fk_employees_department
        FOREIGN KEY (department) REFERENCES Departments (department_id);

ALTER TABLE Employee_Salary
    ADD INDEX idx_salary_employee_date_id (employee_id, payment_date, id),
    ADD CONSTRAINT fk_salary_employee
        FOREIGN KEY (employee_id) REFERENCES Employees (employee_id),
    ADD CONSTRAINT chk_salary_amount_positive CHECK (amount > 0);
