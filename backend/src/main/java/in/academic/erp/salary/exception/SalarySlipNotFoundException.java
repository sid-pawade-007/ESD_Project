package in.academic.erp.salary.exception;

public class SalarySlipNotFoundException extends RuntimeException {

    public SalarySlipNotFoundException() {
        super("No salary slip is available for this month.");
    }
}
