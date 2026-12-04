package sportspot.identity.service;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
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

    public AccountService(AppUserRepository users, PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    public AppUser register(String email, String password, String displayName) {
        validatePasswordLength(password);
        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        if (users.findByCanonicalEmail(normalizedEmail).isPresent()) {
            throw duplicateEmail();
        }

        AppUser account = AppUser.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(password))
                .displayName(displayName.strip())
                .role(Role.PLAYER)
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
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes");
        }
    }

    private static ResponseStatusException duplicateEmail() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
    }

    private static ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }
}
