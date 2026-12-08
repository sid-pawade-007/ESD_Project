package in.academic.erp.salary.dto;

public record EmployeeProfile(
        String employeeId,
        String firstName,
        String lastName,
        Integer departmentId,
        String departmentName,
        String title,
        String email) {
}
