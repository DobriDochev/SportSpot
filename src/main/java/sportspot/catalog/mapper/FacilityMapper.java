package sportspot.catalog.mapper;

import org.springframework.stereotype.Component;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.dto.SportSummaryDto;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.Sport;

import java.util.Comparator;
import java.util.List;

@Component
public class FacilityMapper {

    public SportSummaryDto toSportSummaryDto(Sport sport) {
        return new SportSummaryDto(
                sport.getId(),
                sport.getCode(),
                sport.getName()
        );
    }

    public FacilitySummaryDto toSummaryDto(Facility facility) {
        List<SportSummaryDto> sports = facility.getSports().stream()
                .map(this::toSportSummaryDto)
                .sorted(Comparator.comparing(SportSummaryDto::name))
                .toList();

        return new FacilitySummaryDto(
                facility.getId(),
                facility.getName(),
                facility.getAddress(),
                facility.getLatitude(),
                facility.getLongitude(),
                facility.isIndoor(),
                facility.getManagementType(),
                facility.getMaintenanceStatus(),
                sports
        );
    }

    public FacilityDetailDto toDetailDto(Facility facility) {
        List<SportSummaryDto> sports = facility.getSports().stream()
                .map(this::toSportSummaryDto)
                .sorted(Comparator.comparing(SportSummaryDto::name))
                .toList();

        String ownerDisplayName = facility.getOwner() != null
                ? facility.getOwner().getDisplayName()
                : null;

        return new FacilityDetailDto(
                facility.getId(),
                facility.getName(),
                facility.getAddress(),
                facility.getLatitude(),
                facility.getLongitude(),
                facility.isIndoor(),
                facility.getManagementType(),
                facility.getSurface(),
                facility.getOpeningHours(),
                facility.getMaintenanceStatus(),
                facility.isActive(),
                ownerDisplayName,
                sports
        );
    }
}