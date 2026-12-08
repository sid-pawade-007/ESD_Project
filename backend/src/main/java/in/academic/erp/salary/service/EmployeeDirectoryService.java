package in.academic.erp.salary.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import in.academic.erp.salary.dto.DepartmentOption;
import in.academic.erp.salary.dto.EmployeeProfile;
import in.academic.erp.salary.repository.DepartmentRepository;
import in.academic.erp.salary.repository.EmployeeRepository;

@Service
@Transactional(readOnly = true)
public class EmployeeDirectoryService {

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;

    public EmployeeDirectoryService(EmployeeRepository employees, DepartmentRepository departments) {
        this.employees = employees;
        this.departments = departments;
    }

    public List<EmployeeProfile> searchEmployees(String query, Integer departmentId) {
        var term = query == null ? "" : query.strip();
        var escaped = term.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return employees.searchDirectory("%" + escaped + "%", departmentId);
    }

    public List<DepartmentOption> getDepartments() {
        return departments.findOptions();
    }
}
