package in.academic.erp.salary.service;

import in.academic.erp.salary.dto.EmployeeProfile;
import in.academic.erp.salary.dto.SalaryPayment;
import in.academic.erp.salary.dto.SalarySummary;
import in.academic.erp.salary.entity.SalaryDisbursement;
import in.academic.erp.salary.exception.EmployeeNotFoundException;
import in.academic.erp.salary.repository.EmployeeRepository;
import in.academic.erp.salary.repository.SalaryDisbursementRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SalaryReadService {

    private final EmployeeRepository employees;
    private final SalaryDisbursementRepository disbursements;

    public SalaryReadService(EmployeeRepository employees, SalaryDisbursementRepository disbursements) {
        this.employees = employees;
        this.disbursements = disbursements;
    }

    public EmployeeProfile getProfile(String employeeId) {
        var employee = employees.findById(employeeId).orElseThrow(EmployeeNotFoundException::new);
        var department = employee.getDepartment();
        return new EmployeeProfile(employee.getId(), employee.getFirstName(), employee.getLastName(),
                department.getId(), department.getName(), employee.getTitle(), employee.getEmail());
    }

    public SalarySummary getSummary(String employeeId, int year, int month) {
        var monthlyPeriod = new SalaryPeriod(year, month);
        var annualPeriod = new SalaryPeriod(year, null);
        requireEmployee(employeeId);

        var monthly = disbursements.summarize(employeeId, monthlyPeriod.firstDate(), monthlyPeriod.lastDate());
        var annual = disbursements.summarize(employeeId, annualPeriod.firstDate(), annualPeriod.lastDate());
        var latestPayment = disbursements.findFirstByEmployeeIdOrderByPaymentDateDescIdDesc(employeeId)
                .map(SalaryReadService::toPayment)
                .orElse(null);

        return new SalarySummary(year, month, monthly.getPaymentCount(), formatAmount(monthly.getTotal()),
                formatAmount(annual.getTotal()), latestPayment);
    }

    public List<SalaryPayment> getHistory(String employeeId, Integer year, Integer month, HistorySort sort) {
        var period = new SalaryPeriod(year, month);
        requireEmployee(employeeId);

        var direction = sort == HistorySort.ASC ? Sort.Direction.ASC : Sort.Direction.DESC;
        var ordering = Sort.by(direction, "paymentDate", "id");
        var history = year == null
                ? disbursements.findByEmployeeId(employeeId, ordering)
                : disbursements.findByEmployeeIdAndPaymentDateBetween(
                        employeeId, period.firstDate(), period.lastDate(), ordering);
        return history.stream().map(SalaryReadService::toPayment).toList();
    }

    private void requireEmployee(String employeeId) {
        if (!employees.existsById(employeeId)) {
            throw new EmployeeNotFoundException();
        }
    }

    private static SalaryPayment toPayment(SalaryDisbursement disbursement) {
        return new SalaryPayment(disbursement.getId(), disbursement.getPaymentDate(),
                formatAmount(disbursement.getAmount()), disbursement.getDescription());
    }

    private static String formatAmount(BigDecimal amount) {
        return amount == null ? "0.00" : amount.setScale(2).toPlainString();
    }
}
