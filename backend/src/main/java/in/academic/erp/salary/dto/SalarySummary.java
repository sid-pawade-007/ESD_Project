package in.academic.erp.salary.dto;

public record SalarySummary(
        int year,
        int month,
        long monthCount,
        String monthTotal,
        String yearTotal,
        SalaryPayment latestPayment) {
}
