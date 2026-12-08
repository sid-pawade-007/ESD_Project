package in.academic.erp.salary.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import in.academic.erp.salary.exception.InvalidSalaryPeriodException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SalaryPeriodTest {

    @Test
    void leapMonthUsesInclusiveCalendarDates() {
        var period = new SalaryPeriod(2028, 2);

        assertEquals(LocalDate.of(2028, 2, 1), period.firstDate());
        assertEquals(LocalDate.of(2028, 2, 29), period.lastDate());
    }

    @Test
    void yearUsesInclusiveCalendarDatesWithinMySqlDateRange() {
        var period = new SalaryPeriod(9999, null);

        assertEquals(LocalDate.of(9999, 1, 1), period.firstDate());
        assertEquals(LocalDate.of(9999, 12, 31), period.lastDate());
    }

    @Test
    void requiresYearForMonthFilter() {
        assertThrows(InvalidSalaryPeriodException.class, () -> new SalaryPeriod(null, 11));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 13})
    void rejectsInvalidMonths(int month) {
        assertThrows(InvalidSalaryPeriodException.class, () -> new SalaryPeriod(2026, month));
    }

    @ParameterizedTest
    @ValueSource(ints = {999, 10000})
    void rejectsYearsOutsideMySqlDateRange(int year) {
        assertThrows(InvalidSalaryPeriodException.class, () -> new SalaryPeriod(year, null));
    }
}
