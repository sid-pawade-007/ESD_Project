package in.academic.erp.salary.controller;

import in.academic.erp.salary.dto.ApiError;
import in.academic.erp.salary.dto.SessionStatus;
import in.academic.erp.salary.security.ErpPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AuthController {

    @GetMapping("/api/auth/me")
    SessionStatus currentSession(@AuthenticationPrincipal ErpPrincipal account, CsrfToken csrf) {
        return new SessionStatus(account.employeeId(), account.displayName(), account.role(),
                new SessionStatus.Csrf(csrf.getHeaderName(), csrf.getToken()));
    }

    // The browser can confirm its session on a backend-only run before the React pages are built.
    @GetMapping({"/employee", "/admin"})
    ResponseEntity<Void> dashboard(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(URI.create(request.getContextPath() + "/api/auth/me"))
                .build();
    }

    @GetMapping(value = "/login", params = "error")
    ResponseEntity<ApiError> signInError(HttpServletRequest request) {
        var status = HttpStatus.UNAUTHORIZED;
        return ResponseEntity.status(status)
                .body(ApiError.of(status, "Google sign-in could not be completed.", request.getRequestURI()));
    }

    // Spring's OAuth filter handles this request when Google is configured.
    @GetMapping("/oauth2/authorization/google")
    ResponseEntity<ApiError> googleUnavailable(HttpServletRequest request) {
        var status = HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status)
                .body(ApiError.of(status, "Google sign-in is unavailable.", request.getRequestURI()));
    }
}
