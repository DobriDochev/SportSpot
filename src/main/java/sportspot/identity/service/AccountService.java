package sportspot.identity.service;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import sportspot.common.exception.BusinessRuleException;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Service
public class AccountService {
    private static final Set<String> EMAIL_CONSTRAINTS =
            Set.of("app_user_email_key", "app_user_email_lower_uidx");

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CurrentAccountAccess currentAccount;

    public AccountService(AppUserRepository users, PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager, CurrentAccountAccess currentAccount) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.currentAccount = currentAccount;
    }

    public AppUser register(String email, String password, String displayName) {
        return createAccount(email, password, displayName, Role.PLAYER);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public AppUser createOwner(String email, String password, String displayName) {
        currentAccount.requireActiveRole(Role.ADMIN);
        return createAccount(email, password, displayName, Role.OWNER);
    }

    private AppUser createAccount(String email, String password, String displayName, Role role) {
        validatePasswordLength(password);
        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        if (users.findByCanonicalEmail(normalizedEmail).isPresent()) {
            throw duplicateEmail();
        }

        AppUser account = AppUser.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(password))
                .displayName(displayName.strip())
                .role(role)
                .build();
        try {
            return users.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && violation.getConstraintName() != null
                    && EMAIL_CONSTRAINTS.contains(violation.getConstraintName())) {
                throw duplicateEmail();
            }
            throw exception;
        }
    }

    public AppUser login(String email, String password) {
        validatePasswordLength(password);
        try {
            var authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, password));
            return users.findByEmail(authentication.getName()).orElseThrow(AccountService::invalidCredentials);
        } catch (BadCredentialsException | AccountStatusException exception) {
            throw invalidCredentials();
        }
    }

    private static void validatePasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessRuleException("INVALID_PASSWORD_LENGTH",
                    "Паролата може да заема най-много 72 байта в UTF-8.", HttpStatus.BAD_REQUEST);
        }
    }

    private static BusinessRuleException duplicateEmail() {
        return new BusinessRuleException("EMAIL_ALREADY_REGISTERED", "Имейлът вече е регистриран.", HttpStatus.CONFLICT);
    }

    private static BusinessRuleException invalidCredentials() {
        return new BusinessRuleException("INVALID_CREDENTIALS", "Невалиден имейл или парола.", HttpStatus.UNAUTHORIZED);
    }
}
