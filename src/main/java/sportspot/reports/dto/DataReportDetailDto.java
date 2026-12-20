package sportspot.reports.dto;

import sportspot.reports.entity.ReportStatus;
import sportspot.reports.entity.ReportTargetField;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record DataReportDetailDto(
        UUID id,
        UUID facilityId,
        String facilityName,
        String facilityManagementType,
        String currentMaintenanceStatus,
        String currentOpeningHours,
        Map<DayOfWeek, String> currentOpeningHoursByDay,
        UUID reporterId,
        String reporterDisplayName,
        String category,
        String description,
        ReportTargetField targetField,
        String proposedValue,
        ReportStatus status,
        String rejectionReason,
        UUID reviewedById,
        String reviewedByDisplayName,
        Instant reviewedAt,
        Instant createdAt
) {
}