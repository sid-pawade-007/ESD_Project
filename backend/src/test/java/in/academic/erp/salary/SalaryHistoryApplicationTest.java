package in.academic.erp.salary;

import static org.junit.jupiter.api.Assertions.assertTrue;

import in.academic.erp.salary.entity.Department;
import in.academic.erp.salary.entity.Employee;
import in.academic.erp.salary.entity.SalaryDisbursement;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

class SalaryHistoryApplicationTest {

    @Test
    void startsAndQueriesTheMappedTables() {
        try (var context = new SpringApplicationBuilder(SalaryHistoryApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("smoke")
                .run()) {
            var entityManagerFactory = context.getBean(EntityManagerFactory.class);
            try (var entityManager = entityManagerFactory.createEntityManager()) {
                assertHasNoRows(entityManager, "select department from Department department", Department.class);
                assertHasNoRows(entityManager, "select employee from Employee employee", Employee.class);
                assertHasNoRows(entityManager, "select salary from SalaryDisbursement salary", SalaryDisbursement.class);
            }
        }
    }

    private <T> void assertHasNoRows(EntityManager entityManager, String query, Class<T> type) {
        assertTrue(entityManager.createQuery(query, type).getResultList().isEmpty());
    }
}
