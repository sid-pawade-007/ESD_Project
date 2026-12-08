package in.academic.erp.salary.dto;

import in.academic.erp.salary.security.ErpRole;

public record SessionStatus(String employeeId, String displayName, ErpRole role, Csrf csrf) {

    public record Csrf(String headerName, String token) {
    }
}
