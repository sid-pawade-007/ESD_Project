package in.academic.erp.salary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import in.academic.erp.salary.dto.DepartmentOption;
import in.academic.erp.salary.dto.EmployeeProfile;
import in.academic.erp.salary.service.EmployeeDirectoryService;

class EmployeeDirectoryIntegrationTest {

    private static ConfigurableApplicationContext context;
    private static EmployeeDirectoryService directory;

    @BeforeAll
    static void startApplicationWithFixtures() {
        context = new SpringApplicationBuilder(SalaryHistoryApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("smoke")
                .run("--spring.datasource.url=jdbc:h2:mem:employee_directory_integration");
        directory = context.getBean(EmployeeDirectoryService.class);
        var jdbc = context.getBean(JdbcTemplate.class);
        jdbc.update("""
                INSERT INTO Departments (department_id, name, capacity) VALUES
                    (2, 'Human Resources', 10), (3, 'Library Services', 8), (1, 'Academic Services', 15)
                """);
        jdbc.update("""
                INSERT INTO Employees (employee_id, first_name, last_name, email, title, department) VALUES
                    ('EMP003', 'Meera', 'Example', 'meera!_%@example.com', 'Library Assistant', 3),
                    ('EMP001', 'Asha', 'Sample', 'asha.employee@example.com', 'Coordinator', 1),
                    ('EMP002', 'Dev', 'Sample', 'dev.admin@example.com', 'Officer', 2)
                """);
    }

    @AfterAll
    static void closeApplication() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void returnsDepartmentOptionsAndTheFullDirectoryInOrder() {
        assertEquals(List.of(new DepartmentOption(1, "Academic Services"),
                new DepartmentOption(2, "Human Resources"), new DepartmentOption(3, "Library Services")),
                directory.getDepartments());
        assertEquals(List.of("EMP001", "EMP002", "EMP003"), employeeIds(null, null));
        assertEquals(List.of("EMP002"), employeeIds(" ", 2));
    }

    @Test
    void searchesNameIdAndEmailAndCombinesSearchWithDepartment() {
        assertEquals(List.of("EMP001"), employeeIds("  ASHA sam  ", null));
        assertEquals(List.of("EMP003"), employeeIds("eMp003", null));
        assertEquals(List.of("EMP002"), employeeIds("Dev.ADMIN@", null));
        assertEquals(List.of("EMP002"), employeeIds("sample", 2));
        assertTrue(employeeIds("sample", 3).isEmpty());
    }

    @Test
    void matchesSqlWildcardCharactersLiterally() {
        assertEquals(List.of("EMP003"), employeeIds("!_%", null));
        assertEquals(List.of("EMP003"), employeeIds("%", null));
        assertEquals(List.of("EMP003"), employeeIds("_", null));
        assertTrue(employeeIds("%_", null).isEmpty());
    }

    private List<String> employeeIds(String query, Integer departmentId) {
        return directory.searchEmployees(query, departmentId).stream().map(EmployeeProfile::employeeId).toList();
    }
}
