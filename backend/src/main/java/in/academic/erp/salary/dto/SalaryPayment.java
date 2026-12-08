package in.academic.erp.salary.dto;

import java.time.LocalDate;

public record SalaryPayment(Long id, LocalDate paymentDate, String amount, String description) {
}
