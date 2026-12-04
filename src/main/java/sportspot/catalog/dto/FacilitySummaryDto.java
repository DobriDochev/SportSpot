package sportspot.catalog.dto;

import java.util.List;
import java.util.UUID;

public record FacilitySummaryDto(
        UUID id,
        String name,
        String address,
        double latitude,
        double longitude,
        boolean indoor,
        String managementType,
        String maintenanceStatus,
        List<SportSummaryDto> sports
) {
}