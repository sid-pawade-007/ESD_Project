package in.academic.erp.salary.controller;

import in.academic.erp.salary.dto.DepartmentOption;
import in.academic.erp.salary.dto.EmployeeProfile;
import in.academic.erp.salary.dto.SalaryPayment;
import in.academic.erp.salary.service.EmployeeDirectoryService;
import in.academic.erp.salary.service.SalaryReadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
class AdminController {

    static final String EMPLOYEE_ID_PATTERN = "[a-zA-Z0-9_-]{1,20}";

    private final EmployeeDirectoryService directory;
    private final SalaryReadService salaries;

    AdminController(EmployeeDirectoryService directory, SalaryReadService salaries) {
        this.directory = directory;
        this.salaries = salaries;
    }

    @GetMapping("/departments")
    List<DepartmentOption> departments() {
        return directory.getDepartments();
    }

    @GetMapping("/employees")
    List<EmployeeProfile> employees(@RequestParam(required = false) @Size(max = 254) String q,
            @RequestParam(required = false) @Positive Integer departmentId) {
        return directory.searchEmployees(q, departmentId);
    }

    @GetMapping("/employees/{employeeId}")
    EmployeeProfile profile(@PathVariable @Pattern(regexp = EMPLOYEE_ID_PATTERN) String employeeId) {
        return salaries.getProfile(employeeId);
    }

    @GetMapping("/employees/{employeeId}/salary/history")
    List<SalaryPayment> history(@PathVariable @Pattern(regexp = EMPLOYEE_ID_PATTERN) String employeeId,
            @Valid @ModelAttribute HistoryQuery query) {
        return salaries.getHistory(employeeId, query.year(), query.month(), query.ordering());
    }
}
