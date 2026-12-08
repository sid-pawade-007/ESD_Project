package in.academic.erp.salary.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import in.academic.erp.salary.entity.SalaryDisbursement;

public interface SalaryDisbursementRepository extends Repository<SalaryDisbursement, Long> {

    List<SalaryDisbursement> findByEmployeeId(String employeeId, Sort sort);

    List<SalaryDisbursement> findByEmployeeIdAndPaymentDateBetween(
            String employeeId, LocalDate firstDate, LocalDate lastDate, Sort sort);

    Optional<SalaryDisbursement> findFirstByEmployeeIdOrderByPaymentDateDescIdDesc(String employeeId);

    @Query("""
            select count(payment.id) as paymentCount, sum(payment.amount) as total
            from SalaryDisbursement payment
            where payment.employee.id = :employeeId
                and payment.paymentDate between :firstDate and :lastDate
            """)
    SalaryTotals summarize(@Param("employeeId") String employeeId,
            @Param("firstDate") LocalDate firstDate, @Param("lastDate") LocalDate lastDate);

    interface SalaryTotals {

        long getPaymentCount();

        BigDecimal getTotal();
    }
}
