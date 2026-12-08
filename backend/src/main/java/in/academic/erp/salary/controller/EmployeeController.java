package in.academic.erp.salary.controller;

import in.academic.erp.salary.dto.EmployeeProfile;
import in.academic.erp.salary.dto.SalaryPayment;
import in.academic.erp.salary.dto.SalarySummary;
import in.academic.erp.salary.security.ErpPrincipal;
import in.academic.erp.salary.service.SalaryReadService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employee")
class EmployeeController {

    private final SalaryReadService salaries;

    EmployeeController(SalaryReadService salaries) {
        this.salaries = salaries;
    }

    @GetMapping("/profile")
    EmployeeProfile profile(@AuthenticationPrincipal ErpPrincipal account) {
        return salaries.getProfile(account.employeeId());
    }

    @GetMapping("/salary/summary")
    SalarySummary summary(@AuthenticationPrincipal ErpPrincipal account, @RequestParam int year,
            @RequestParam int month) {
        return salaries.getSummary(account.employeeId(), year, month);
    }

    @GetMapping("/salary/history")
    List<SalaryPayment> history(@AuthenticationPrincipal ErpPrincipal account,
            @Valid @ModelAttribute HistoryQuery query) {
        return salaries.getHistory(account.employeeId(), query.year(), query.month(), query.ordering());
    }
}
