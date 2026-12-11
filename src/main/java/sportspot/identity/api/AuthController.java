package sportspot.identity.api;

import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sportspot.identity.config.AccessTokens;
import sportspot.identity.service.AccountService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AccountService accounts;
    private final AccessTokens tokens;

    public AuthController(AccountService accounts, AccessTokens tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse register(@Valid @RequestBody RegisterRequest request) {
        return AccountResponse.from(accounts.register(request.email(), request.password(), request.displayName()));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        var account = accounts.login(request.email(), request.password());
        var response = new LoginResponse(tokens.issue(account), "Bearer", AccessTokens.LIFETIME.toSeconds(),
                AccountResponse.from(account));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    }

}
