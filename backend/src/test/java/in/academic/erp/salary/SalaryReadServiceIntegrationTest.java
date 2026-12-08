package in.academic.erp.salary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import in.academic.erp.salary.dto.SalaryPayment;
import in.academic.erp.salary.exception.EmployeeNotFoundException;
import in.academic.erp.salary.service.HistorySort;
import in.academic.erp.salary.service.SalaryReadService;

class SalaryReadServiceIntegrationTest {

    private static ConfigurableApplicationContext context;
    private static SalaryReadService service;

    @BeforeAll
    static void startApplicationWithFixtures() {
        context = new SpringApplicationBuilder(SalaryHistoryApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("smoke")
                .run("--spring.datasource.url=jdbc:h2:mem:salary_read_integration");
        service = context.getBean(SalaryReadService.class);
        var jdbc = context.getBean(JdbcTemplate.class);
        jdbc.update("INSERT INTO Departments (department_id, name, capacity) VALUES (1, 'Academic Services', 15)");
        jdbc.update("""
                INSERT INTO Employees (employee_id, first_name, last_name, email, title, department) VALUES
                    ('EMP001', 'Asha', 'Sample', 'asha.employee@example.com', 'Academic Coordinator', 1),
                    ('EMP002', 'Dev', 'Sample', 'dev.employee@example.com', 'Officer', 1),
                    ('EMP003', 'Meera', 'Example', 'meera.employee@example.com', 'Assistant', 1)
                """);
        jdbc.update("""
                INSERT INTO Employee_Salary (id, employee_id, payment_date, amount, description) VALUES
                    (1, 'EMP001', DATE '2025-12-31', 150.10, 'Prior year'),
                    (2, 'EMP001', DATE '2026-01-01', 900.20, 'First day of year'),
                    (3, 'EMP001', DATE '2026-11-01', 250.01, 'First day of month'),
                    (4, 'EMP001', DATE '2026-11-30', 1000.05, 'November disbursement'),
                    (5, 'EMP001', DATE '2026-11-30', 200.07, 'November supplement'),
                    (6, 'EMP001', DATE '2026-12-01', 110.20, 'December disbursement'),
                    (7, 'EMP001', DATE '2026-12-01', 75.42, 'December supplement'),
                    (8, 'EMP002', DATE '2026-11-30', 98765.43, 'Other employee')
                """);
    }

    @AfterAll
    static void closeApplication() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void readsTheEmployeeProfileAndDepartment() {
        var profile = service.getProfile("EMP001");

        assertEquals("EMP001", profile.employeeId());
        assertEquals("Asha", profile.firstName());
        assertEquals("Sample", profile.lastName());
        assertEquals(1, profile.departmentId());
        assertEquals("Academic Services", profile.departmentName());
        assertEquals("Academic Coordinator", profile.title());
        assertEquals("asha.employee@example.com", profile.email());
    }

    @Test
    void summarizesCalendarPeriodsAndFindsLatestPaymentAcrossAllPeriods() {
        var summary = service.getSummary("EMP001", 2026, 11);

        assertEquals(2026, summary.year());
        assertEquals(11, summary.month());
        assertEquals(3L, summary.monthCount());
        assertEquals("1450.13", summary.monthTotal());
        assertEquals("2535.95", summary.yearTotal());
        assertEquals(7L, summary.latestPayment().id());
        assertEquals(LocalDate.of(2026, 12, 1), summary.latestPayment().paymentDate());
        assertEquals("75.42", summary.latestPayment().amount());
        assertEquals("December supplement", summary.latestPayment().description());
    }

    @Test
    void appliesHistoryFiltersAndOrdersSameDayPaymentsById() {
        assertEquals(List.of(3L, 4L, 5L), paymentIds(service.getHistory("EMP001", 2026, 11, HistorySort.ASC)));
        assertEquals(List.of(5L, 4L, 3L), paymentIds(service.getHistory("EMP001", 2026, 11, HistorySort.DESC)));
        assertEquals(List.of(7L, 6L, 5L, 4L, 3L, 2L), paymentIds(service.getHistory("EMP001", 2026, null, null)));
        assertEquals(List.of(7L, 6L, 5L, 4L, 3L, 2L, 1L), paymentIds(service.getHistory("EMP001", null, null, null)));
        assertTrue(service.getHistory("EMP001", 2026, 2, null).isEmpty());
    }

    @Test
    void distinguishesEmptySalaryHistoryFromMissingEmployee() {
        var summary = service.getSummary("EMP003", 2026, 11);

        assertEquals(0L, summary.monthCount());
        assertEquals("0.00", summary.monthTotal());
        assertEquals("0.00", summary.yearTotal());
        assertNull(summary.latestPayment());
        assertTrue(service.getHistory("EMP003", 2026, 11, null).isEmpty());
        assertThrows(EmployeeNotFoundException.class, () -> service.getHistory("EMP404", 2026, 11, null));
    }

    private static List<Long> paymentIds(List<SalaryPayment> payments) {
        return payments.stream().map(SalaryPayment::id).toList();
    }
}
