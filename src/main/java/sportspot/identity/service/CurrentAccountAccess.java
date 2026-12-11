package sportspot.identity.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import sportspot.common.exception.BusinessRuleException;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;

@Component
public class CurrentAccountAccess {
    private final AppUserRepository users;

    public CurrentAccountAccess(AppUserRepository users) {
        this.users = users;
    }

    public AppUser requireActiveRole(Role role) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AuthenticationCredentialsNotFoundException("Authentication is required");
        }
        return users.findByEmail(authentication.getName())
                .filter(account -> account.isActive() && account.getRole() == role)
                .orElseThrow(() -> new BusinessRuleException("FORBIDDEN_ROLE",
                        "This operation requires an active " + role + " account", HttpStatus.FORBIDDEN));
    }
}
