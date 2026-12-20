package sportspot.search.dto;

import sportspot.weather.model.SuitabilityStatus;

import java.util.List;
import java.util.UUID;

public record SearchFacilityResult(
        UUID facilityId,
        String name,
        String address,
        double latitude,
        double longitude,
        boolean indoor,
        String managementType,
        String surface,
        String maintenanceStatus,
        double distanceKm,
        boolean matchesDistrict,
        FacilityAvailabilityStatus availabilityStatus,
        boolean availableForInterval,
        boolean coordinationOnly,
        boolean exclusiveReservationAvailable,
        String availabilityNote,
        SuitabilityStatus weatherStatus,
        Double weatherScorePercent,
        boolean weatherSuitabilityProven,
        List<String> riskFactors,
        String weatherExplanation
) {
    public SearchFacilityResult {
        riskFactors = riskFactors == null ? List.of() : List.copyOf(riskFactors);
    }
}