package in.academic.erp.salary.controller;

import static in.academic.erp.salary.controller.AdminController.EMPLOYEE_ID_PATTERN;

import in.academic.erp.salary.security.ErpPrincipal;
import in.academic.erp.salary.service.SalarySlipService;
import jakarta.validation.constraints.Pattern;
import java.util.Locale;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SalarySlipController {

    private final SalarySlipService slips;

    SalarySlipController(SalarySlipService slips) {
        this.slips = slips;
    }

    @GetMapping("/api/employee/salary/slip")
    ResponseEntity<byte[]> employeeSlip(@AuthenticationPrincipal ErpPrincipal account, @RequestParam int year,
            @RequestParam int month) {
        return attachment(account.employeeId(), year, month);
    }

    @GetMapping("/api/admin/employees/{employeeId}/salary/slip")
    ResponseEntity<byte[]> adminSlip(@PathVariable @Pattern(regexp = EMPLOYEE_ID_PATTERN) String employeeId,
            @RequestParam int year, @RequestParam int month) {
        return attachment(employeeId, year, month);
    }

    private ResponseEntity<byte[]> attachment(String employeeId, int year, int month) {
        var pdf = slips.generate(employeeId, year, month);
        var safeId = employeeId.replaceAll("[^a-zA-Z0-9_-]", "_");
        var filename = String.format(Locale.ROOT, "Salary_Slip_%s_%04d_%02d.pdf", safeId, year, month);
        var disposition = ContentDisposition.attachment().filename(filename).build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(pdf);
    }
}
