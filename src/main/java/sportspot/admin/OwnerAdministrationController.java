package sportspot.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sportspot.identity.api.AccountResponse;
import sportspot.identity.api.RegisterRequest;
import sportspot.identity.service.AccountService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class OwnerAdministrationController {
    private final AccountService accounts;
    private final OwnerAdministrationService owners;

    public OwnerAdministrationController(AccountService accounts, OwnerAdministrationService owners) {
        this.accounts = accounts;
        this.owners = owners;
    }

    @PostMapping("/owners")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createOwner(@Valid @RequestBody RegisterRequest request) {
        return AccountResponse.from(accounts.createOwner(request.email(), request.password(), request.displayName()));
    }

    @PutMapping("/owners/{userId}/activation")
    public AccountResponse activateOwner(@PathVariable UUID userId) {
        return AccountResponse.from(owners.activateOwner(userId));
    }

    @PutMapping("/facilities/{facilityId}/owner")
    public FacilityOwnerResponse assignFacility(@PathVariable UUID facilityId,
                                                @Valid @RequestBody AssignOwnerRequest request) {
        return owners.assignFacility(facilityId, request.ownerId());
    }

    public record AssignOwnerRequest(@NotNull UUID ownerId) {}
}
