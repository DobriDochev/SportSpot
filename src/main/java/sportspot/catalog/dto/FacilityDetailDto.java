package sportspot.catalog.dto;

import java.util.List;
import java.util.UUID;

public record FacilityDetailDto(
        UUID id,
        String name,
        String address,
        double latitude,
        double longitude,
        boolean indoor,
        String managementType,
        String surface,
        String openingHours,
        String maintenanceStatus,
        boolean active,
        String ownerDisplayName,
        List<SportSummaryDto> sports
) {
}