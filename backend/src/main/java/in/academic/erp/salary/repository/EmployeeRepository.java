package in.academic.erp.salary.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import in.academic.erp.salary.dto.EmployeeProfile;
import in.academic.erp.salary.entity.Employee;

public interface EmployeeRepository extends Repository<Employee, String> {

    @EntityGraph(attributePaths = "department")
    Optional<Employee> findById(String id);

    Optional<Employee> findByEmailIgnoreCase(String email);

    boolean existsById(String id);

    @Query("""
            select new in.academic.erp.salary.dto.EmployeeProfile(
                employee.id, employee.firstName, employee.lastName,
                department.id, department.name, employee.title, employee.email)
            from Employee employee join employee.department department
            where (:departmentId is null or department.id = :departmentId)
                and (lower(concat(employee.firstName, ' ', employee.lastName)) like lower(:pattern) escape '!'
                    or lower(employee.id) like lower(:pattern) escape '!'
                    or lower(employee.email) like lower(:pattern) escape '!')
            order by employee.firstName, employee.lastName, employee.id
            """)
    List<EmployeeProfile> searchDirectory(@Param("pattern") String pattern,
            @Param("departmentId") Integer departmentId);
}
