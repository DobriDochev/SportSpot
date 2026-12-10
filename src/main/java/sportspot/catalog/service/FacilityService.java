package sportspot.catalog.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.FacilityFilterRequest;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.mapper.FacilityMapper;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.ResourceNotFoundException;

import java.util.List;
import java.util.UUID;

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
}