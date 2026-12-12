package sportspot.catalog.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.identity.model.Role;
import sportspot.identity.service.CurrentAccountAccess;
import java.util.UUID;
import java.util.List;
@Component
public class ManagedFacilityAccess {
    private final FacilityRepository facilities;
    private final CurrentAccountAccess accounts;

    public ManagedFacilityAccess(FacilityRepository facilities, CurrentAccountAccess accounts) {
        this.facilities = facilities;
        this.accounts = accounts;
    }

    public UUID requireActiveOwner() {
        return accounts.requireActiveRole(Role.OWNER).getId();
    }

    /** Keeps ownership stable until the caller's write transaction ends. */
    public Facility lockOwnedFacility(UUID facilityId, UUID ownerId) {
        var facility = facilities.findByIdForUpdate(facilityId)
                .orElseThrow(() -> new ResourceNotFoundException("FACILITY_NOT_FOUND", "Facility not found"));
        if (!"MANAGED".equals(facility.getManagementType())
                || facility.getOwner() == null || !ownerId.equals(facility.getOwner().getId())) {
            throw new BusinessRuleException("FACILITY_NOT_OWNED",
                    "The facility is not assigned to this owner", HttpStatus.FORBIDDEN);
        }
        return facility;
    }
    public List<UUID> findOwnedFacilityIds(UUID ownerId) {
        return facilities.findAllByOwner_IdAndManagementType(ownerId, "MANAGED").stream()
                .map(Facility::getId)
                .toList();
    }
}
