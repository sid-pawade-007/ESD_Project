package in.academic.erp.salary.repository;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import in.academic.erp.salary.dto.DepartmentOption;
import in.academic.erp.salary.entity.Department;

public interface DepartmentRepository extends Repository<Department, Integer> {

    @Query("""
            select new in.academic.erp.salary.dto.DepartmentOption(department.id, department.name)
            from Department department
            order by department.name, department.id
            """)
    List<DepartmentOption> findOptions();
}
