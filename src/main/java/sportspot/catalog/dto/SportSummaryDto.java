package sportspot.catalog.dto;

import java.util.UUID;

public record SportSummaryDto(
        UUID id,
        String code,
        String name
) {
}