package sportspot.admin;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;
import sportspot.identity.service.CurrentAccountAccess;

import java.util.UUID;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class OwnerAdministrationService {
    private final AppUserRepository users;
    private final FacilityRepository facilities;
    private final CurrentAccountAccess accounts;

    public OwnerAdministrationService(AppUserRepository users, FacilityRepository facilities, CurrentAccountAccess accounts) {
        this.users = users;
        this.facilities = facilities;
        this.accounts = accounts;
    }

    @Transactional
    public AppUser activateOwner(UUID userId) {
        accounts.requireActiveRole(Role.ADMIN);
        AppUser user = findUser(userId);
        if (user.getRole() == Role.ADMIN) {
            throw new BusinessRuleException("ADMIN_ROLE_CONFLICT",
                    "An administrator account cannot be activated as an owner", HttpStatus.CONFLICT);
        }
        user.setRole(Role.OWNER);
        user.setActive(true);
        return user;
    }

    @Transactional
    public FacilityOwnerResponse assignFacility(UUID facilityId, UUID ownerId) {
        accounts.requireActiveRole(Role.ADMIN);
        var facility = facilities.findByIdForUpdate(facilityId)
                .orElseThrow(() -> new ResourceNotFoundException("FACILITY_NOT_FOUND", "Facility not found"));
        if (!"MANAGED".equals(facility.getManagementType())) {
            throw new BusinessRuleException("FACILITY_NOT_MANAGED",
                    "Only managed facilities can be assigned", HttpStatus.CONFLICT);
        }
        AppUser owner = findUser(ownerId);
        if (owner.getRole() != Role.OWNER || !owner.isActive()) {
            throw new BusinessRuleException("OWNER_NOT_ACTIVE",
                    "The account must be an active owner", HttpStatus.CONFLICT);
        }
        facility.setOwner(owner);
        return new FacilityOwnerResponse(facilityId, ownerId);
    }

    private AppUser findUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Account not found"));
    }
}
