package in.academic.erp.salary.exception;

public class EmployeeNotFoundException extends RuntimeException {

    public EmployeeNotFoundException() {
        super("Employee was not found.");
    }
}
