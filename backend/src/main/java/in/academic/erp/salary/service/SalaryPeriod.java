package in.academic.erp.salary.service;

import in.academic.erp.salary.exception.InvalidSalaryPeriodException;
import java.time.LocalDate;
import java.time.YearMonth;

record SalaryPeriod(Integer year, Integer month) {

    SalaryPeriod {
        if (year != null && (year < 1000 || year > 9999)) {
            throw new InvalidSalaryPeriodException("Year must be between 1000 and 9999.");
        }
        if (month != null && (month < 1 || month > 12)) {
            throw new InvalidSalaryPeriodException("Month must be between 1 and 12.");
        }
        if (month != null && year == null) {
            throw new InvalidSalaryPeriodException("A year is required when filtering by month.");
        }
    }

    LocalDate firstDate() {
        return LocalDate.of(year, month == null ? 1 : month, 1);
    }

    LocalDate lastDate() {
        return YearMonth.of(year, month == null ? 12 : month).atEndOfMonth();
    }
}
