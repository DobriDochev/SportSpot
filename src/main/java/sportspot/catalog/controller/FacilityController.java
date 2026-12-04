package sportspot.catalog.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.FacilityFilterRequest;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.service.FacilityService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/facilities")
public class FacilityController {

    private final FacilityService facilityService;

    public FacilityController(FacilityService facilityService) {
        this.facilityService = facilityService;
    }

    @GetMapping
    public ResponseEntity<List<FacilitySummaryDto>> getFacilities(@Valid FacilityFilterRequest filter) {
        return ResponseEntity.ok(facilityService.getFacilities(filter));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FacilityDetailDto> getFacilityById(@PathVariable UUID id) {
        return ResponseEntity.ok(facilityService.getFacilityById(id));
    }
}