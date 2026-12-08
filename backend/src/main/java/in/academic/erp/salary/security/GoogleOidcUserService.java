package in.academic.erp.salary.security;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import in.academic.erp.salary.repository.EmployeeRepository;

@Service
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final OidcUserService oidcUsers = new OidcUserService();
    private final EmployeeRepository employees;
    private final Set<String> adminEmails;

    public GoogleOidcUserService(EmployeeRepository employees, @Value("${ERP_ADMIN_EMAILS:}") String adminEmails) {
        this.employees = employees;
        this.adminEmails = Arrays.stream(adminEmails.split(","))
                .map(GoogleOidcUserService::normalizeEmail)
                .filter(email -> !email.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        oidcUsers.setRetrieveUserInfo(request -> false);
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) throws OAuth2AuthenticationException {
        if (!"google".equals(request.getClientRegistration().getRegistrationId())) {
            throw denied();
        }
        return resolveIdentity(oidcUsers.loadUser(request));
    }

    ErpPrincipal resolveIdentity(OidcUser identity) {
        // Spring has validated the ID token before invoking this service.
        var claims = identity.getIdToken().getClaims();
        if (!Boolean.TRUE.equals(claims.get("email_verified")) || !(claims.get("email") instanceof String email)) {
            throw denied();
        }

        var normalizedEmail = normalizeEmail(email);
        var hostedDomain = claims.get("hd");
        var workspaceAccount = hostedDomain instanceof String domain && !domain.isBlank();
        if (normalizedEmail.isEmpty() || (!normalizedEmail.endsWith("@gmail.com") && !workspaceAccount)) {
            throw denied();
        }

        var employee = employees.findByEmailIgnoreCase(normalizedEmail).orElseThrow(GoogleOidcUserService::denied);
        var displayName = employee.getFirstName() + " " + employee.getLastName();
        var role = adminEmails.contains(normalizedEmail) ? ErpRole.ADMIN : ErpRole.USER;
        return new ErpPrincipal(identity, employee.getId(), displayName, role);
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static OAuth2AuthenticationException denied() {
        return new OAuth2AuthenticationException(new OAuth2Error("access_denied"), "Google sign-in failed.");
    }
}
