package sportspot.identity.api;

import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;

import java.util.UUID;

public record AccountResponse(UUID id, String email, String displayName, Role role) {
    public static AccountResponse from(AppUser account) {
        return new AccountResponse(account.getId(), account.getEmail(), account.getDisplayName(), account.getRole());
    }
}
