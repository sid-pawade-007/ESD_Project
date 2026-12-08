package in.academic.erp.salary.security;

import java.io.Serial;
import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

public final class ErpPrincipal extends DefaultOidcUser {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String employeeId;
    private final String displayName;
    private final ErpRole role;

    public ErpPrincipal(OidcUser identity, String employeeId, String displayName, ErpRole role) {
        super(List.of(new SimpleGrantedAuthority("ROLE_" + role.name())), identity.getIdToken());
        this.employeeId = employeeId;
        this.displayName = displayName;
        this.role = role;
    }

    public String employeeId() {
        return employeeId;
    }

    public String displayName() {
        return displayName;
    }

    public ErpRole role() {
        return role;
    }

    @Override
    public String toString() {
        return "ErpPrincipal[role=" + role + "]";
    }
}
