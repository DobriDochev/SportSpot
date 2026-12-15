package sportspot.catalog.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.FacilityFilterRequest;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.dto.UpdateFacilityProfileRequest;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.mapper.FacilityMapper;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class FacilityService {

    private final FacilityRepository facilityRepository;
    private final FacilityMapper facilityMapper;

    public FacilityService(FacilityRepository facilityRepository, FacilityMapper facilityMapper) {
        this.facilityRepository = facilityRepository;
        this.facilityMapper = facilityMapper;
    }

    public List<FacilitySummaryDto> getFacilities(FacilityFilterRequest filter) {
        String normalizedSport = (filter != null && filter.sport() != null && !filter.sport().isBlank())
                ? filter.sport().trim()
                : null;
        Boolean indoor = filter != null ? filter.indoor() : null;

        return facilityRepository.findActiveFacilities(normalizedSport, indoor).stream()
                .map(facilityMapper::toSummaryDto)
                .toList();
    }

    public FacilityDetailDto getFacilityById(UUID id) {
        Facility facility = facilityRepository.findActiveByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "FACILITY_NOT_FOUND",
                        "Спортен обект с идентификатор " + id + " не е намерен"
                ));

        return facilityMapper.toDetailDto(facility);
    }

    public List<FacilitySummaryDto> getOwnedFacilities(UUID ownerId) {
        return facilityRepository.findAllByOwnerId(ownerId).stream()
                .map(facilityMapper::toSummaryDto)
                .toList();
    }

    public FacilityDetailDto getOwnedFacilityById(UUID facilityId, UUID ownerId) {
        Facility facility = getFacilityAndVerifyOwnership(facilityId, ownerId);
        return facilityMapper.toDetailDto(facility);
    }

    @Transactional
    public FacilityDetailDto updateFacilityProfile(
            UUID facilityId,
            UUID ownerId,
            UpdateFacilityProfileRequest request
    ) {
        Facility facility = getFacilityAndVerifyOwnership(facilityId, ownerId);

        facility.setDescription(request.description() != null ? request.description().trim() : null);
        facility.setSurface(request.surface().trim());
        facility.setMaintenanceStatus(request.maintenanceStatus().trim().toUpperCase());
        facility.setOpeningHours(formatOpeningHoursByDay(request.openingHoursByDay()));

        Facility saved = facilityRepository.save(facility);
        return facilityMapper.toDetailDto(saved);
    }

    private Facility getFacilityAndVerifyOwnership(UUID facilityId, UUID ownerId) {
        Facility facility = facilityRepository.findByIdWithOwnerAndSports(facilityId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "FACILITY_NOT_FOUND",
                        "Спортен обект с идентификатор " + facilityId + " не е намерен"
                ));

        if (facility.getOwner() == null || !facility.getOwner().getId().equals(ownerId)) {
            throw new BusinessRuleException(
                    "FORBIDDEN_FACILITY_ACCESS",
                    "Нямате права за достъп или редакция на този спортен обект",
                    HttpStatus.FORBIDDEN
            );
        }

        return facility;
    }


    private String formatOpeningHoursByDay(Map<DayOfWeek, String> openingHoursByDay) {
        return Arrays.stream(DayOfWeek.values())
                .filter(openingHoursByDay::containsKey)
                .map(day -> day.name() + ": " + openingHoursByDay.get(day).trim())
                .collect(Collectors.joining("; "));
    }
}

