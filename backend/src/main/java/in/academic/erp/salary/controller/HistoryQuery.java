package in.academic.erp.salary.controller;

import in.academic.erp.salary.service.HistorySort;
import jakarta.validation.constraints.Pattern;

record HistoryQuery(Integer year, Integer month, @Pattern(regexp = "asc|desc") String sort) {

    HistorySort ordering() {
        return "asc".equals(sort) ? HistorySort.ASC : HistorySort.DESC;
    }
}
