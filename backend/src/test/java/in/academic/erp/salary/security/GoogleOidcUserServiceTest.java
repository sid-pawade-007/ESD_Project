package in.academic.erp.salary.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

import in.academic.erp.salary.entity.Employee;
import in.academic.erp.salary.repository.EmployeeRepository;

class GoogleOidcUserServiceTest {

    private final EmployeeRepository employees = mock(EmployeeRepository.class);
    private final GoogleOidcUserService service =
            new GoogleOidcUserService(employees, " admin@example.edu , ERP-ADMIN@GMAIL.COM,  ");

    @Test
    void verifiedRegisteredGmailReceivesUserRoleAndRegisteredEmployeeDetails() {
        registerEmployee("erp-user@gmail.com", "EMP001", "Asha", "Sample");

        var user = assertInstanceOf(ErpPrincipal.class, service.loadUser(request("google", Map.of(
                "email", " ERP-User@Gmail.com ", "email_verified", true,
                "role", "ADMIN", "employeeId", "EMP999", "name", "Alternate Name"))));

        assertEquals("EMP001", user.employeeId());
        assertEquals("Asha Sample", user.displayName());
        assertEquals("fixture-subject", user.getName());
        assertEquals(ErpRole.USER, user.role());
        assertEquals(List.of("ROLE_USER"), authorities(user));
    }

    @Test
    void verifiedRegisteredWorkspaceAccountOnAllowlistReceivesAdminRole() {
        registerEmployee("admin@example.edu", "EMP002", "Vivek", "Sample");

        var user = assertInstanceOf(ErpPrincipal.class, service.loadUser(request("google", Map.of(
                "email", "Admin@Example.edu", "email_verified", true, "hd", "example.edu"))));

        assertEquals("EMP002", user.employeeId());
        assertEquals(ErpRole.ADMIN, user.role());
        assertEquals(List.of("ROLE_ADMIN"), authorities(user));
    }

    @Test
    void allowlistedGmailWithoutARegisteredEmployeeIsRejected() {
        when(employees.findByEmailIgnoreCase("erp-admin@gmail.com")).thenReturn(Optional.empty());

        assertDenied("google", Map.of("email", "erp-admin@gmail.com", "email_verified", true));
    }

    @Test
    void unverifiedEmailIsRejectedBeforeEmployeeLookup() {
        assertDenied("google", Map.of("email", "erp-admin@gmail.com", "email_verified", false));

        verifyNoInteractions(employees);
    }

    @Test
    void missingVerificationOrEmailIsRejectedBeforeEmployeeLookup() {
        assertDenied("google", Map.of("email", "erp-admin@gmail.com"));
        assertDenied("google", Map.of("email_verified", true));

        verifyNoInteractions(employees);
    }

    @Test
    void nonGmailAccountWithoutGoogleWorkspaceDomainIsRejected() {
        assertDenied("google", Map.of("email", "admin@example.edu", "email_verified", true));

        verifyNoInteractions(employees);
    }

    @Test
    void aDifferentOAuthRegistrationCannotUseThisMapping() {
        assertDenied("other", Map.of("email", "erp-admin@gmail.com", "email_verified", true));

        verifyNoInteractions(employees);
    }

    private void registerEmployee(String email, String id, String firstName, String lastName) {
        var employee = mock(Employee.class);
        when(employee.getId()).thenReturn(id);
        when(employee.getFirstName()).thenReturn(firstName);
        when(employee.getLastName()).thenReturn(lastName);
        when(employees.findByEmailIgnoreCase(email)).thenReturn(Optional.of(employee));
    }

    private void assertDenied(String registrationId, Map<String, Object> claims) {
        var error = assertThrows(OAuth2AuthenticationException.class,
                () -> service.loadUser(request(registrationId, claims)));
        assertEquals("access_denied", error.getError().getErrorCode());
    }

    private static OidcUserRequest request(String registrationId, Map<String, Object> claims) {
        // The production OIDC provider validates the signed token before building this request.
        var registration = CommonOAuth2Provider.GOOGLE.getBuilder(registrationId)
                .clientId("fixture-client").clientSecret("fixture-secret").build();
        var issuedAt = Instant.now();
        var expiresAt = issuedAt.plusSeconds(300);
        var tokenClaims = new HashMap<>(claims);
        tokenClaims.put("sub", "fixture-subject");
        var idToken = new OidcIdToken("fixture-id-token", issuedAt, expiresAt, tokenClaims);
        var accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER,
                "fixture-access-token", issuedAt, expiresAt, Set.of("openid", "email"));
        return new OidcUserRequest(registration, accessToken, idToken);
    }

    private static List<String> authorities(ErpPrincipal user) {
        return user.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
    }
}
