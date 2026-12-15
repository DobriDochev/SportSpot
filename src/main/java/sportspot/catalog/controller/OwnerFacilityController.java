package sportspot.catalog.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.dto.UpdateFacilityProfileRequest;
import sportspot.catalog.service.FacilityService;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.identity.model.AppUser;
import sportspot.identity.repository.AppUserRepository;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/owner/facilities")
@PreAuthorize("hasRole('OWNER')")
public class OwnerFacilityController {

    private final FacilityService facilityService;
    private final AppUserRepository appUserRepository;

    public OwnerFacilityController(FacilityService facilityService, AppUserRepository appUserRepository) {
        this.facilityService = facilityService;
        this.appUserRepository = appUserRepository;
    }

    @GetMapping
    public ResponseEntity<List<FacilitySummaryDto>> getMyFacilities(Authentication authentication) {
        AppUser owner = resolveCurrentUser(authentication);
        return ResponseEntity.ok(facilityService.getOwnedFacilities(owner.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FacilityDetailDto> getMyFacilityById(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        AppUser owner = resolveCurrentUser(authentication);
        return ResponseEntity.ok(facilityService.getOwnedFacilityById(id, owner.getId()));
    }

    @PutMapping("/{id}/profile")
    public ResponseEntity<FacilityDetailDto> updateProfile(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateFacilityProfileRequest request,
            Authentication authentication
    ) {
        AppUser owner = resolveCurrentUser(authentication);
        return ResponseEntity.ok(facilityService.updateFacilityProfile(id, owner.getId(), request));
    }

    private AppUser resolveCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new BusinessRuleException("UNAUTHORIZED", "Изисква се автентикация", HttpStatus.UNAUTHORIZED);
        }
        return appUserRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Потребителят не е намерен"));
    }
}