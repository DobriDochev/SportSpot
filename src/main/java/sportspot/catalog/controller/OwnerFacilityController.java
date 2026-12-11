package sportspot.catalog.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.OwnerFacilityUpdate;
import sportspot.catalog.service.OwnerFacilityService;

import java.util.UUID;

@RestController
public class OwnerFacilityController {
    private final OwnerFacilityService facilities;

    public OwnerFacilityController(OwnerFacilityService facilities) {
        this.facilities = facilities;
    }

    @PatchMapping("/api/v1/owner/facilities/{id}")
    public FacilityDetailDto update(@PathVariable UUID id, @Valid @RequestBody OwnerFacilityUpdate request) {
        return facilities.update(id, request);
    }
}
