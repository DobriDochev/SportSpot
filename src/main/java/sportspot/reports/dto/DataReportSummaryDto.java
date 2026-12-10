package sportspot.reports.dto;

import sportspot.reports.entity.ReportStatus;
import sportspot.reports.entity.ReportTargetField;

import java.time.Instant;
import java.util.UUID;

public record DataReportSummaryDto(
        UUID id,
        UUID facilityId,
        String facilityName,
        String facilityManagementType,
        String reporterDisplayName,
        String category,
        String description,
        ReportTargetField targetField,
        String proposedValue,
        ReportStatus status,
        Instant createdAt
) {
}