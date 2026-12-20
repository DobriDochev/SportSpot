package sportspot.catalog.service;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.OwnerFacilityUpdate;
import sportspot.catalog.entity.OpeningHours;
import sportspot.catalog.mapper.FacilityMapper;

import java.util.UUID;

@Service
public class OwnerFacilityService {
    private final ManagedFacilityAccess access;
    private final FacilityMapper mapper;

    public OwnerFacilityService(ManagedFacilityAccess access, FacilityMapper mapper) {
        this.access = access;
        this.mapper = mapper;
    }

    @PreAuthorize("hasRole('OWNER')")
    @Transactional
    public FacilityDetailDto update(UUID facilityId, OwnerFacilityUpdate request) {
        UUID ownerId = access.requireActiveOwner();
        var facility = access.lockOwnedFacility(facilityId, ownerId);

        if (request.name() != null) {
            facility.setName(request.name().strip());
        }
        if (request.address() != null) {
            facility.setAddress(request.address().strip());
        }
        if (request.surface() != null) {
            facility.setSurface(request.surface().strip());
        }
        if (request.openingHours() != null) {
            facility.setOpeningHoursByDay(OpeningHours.parse(request.openingHours()));
        }
        if (request.maintenanceStatus() != null) {
            facility.setMaintenanceStatus(request.maintenanceStatus().strip());
        }
        return mapper.toDetailDto(facility);
    }
}
