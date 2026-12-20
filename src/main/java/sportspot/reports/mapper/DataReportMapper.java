package sportspot.reports.mapper;

import org.springframework.stereotype.Component;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.OpeningHours;
import sportspot.identity.model.AppUser;
import sportspot.reports.dto.DataReportDetailDto;
import sportspot.reports.dto.DataReportSummaryDto;
import sportspot.reports.entity.DataReport;

@Component
public class DataReportMapper {

    public DataReportSummaryDto toSummaryDto(DataReport report) {
        Facility facility = report.getFacility();
        AppUser reporter = report.getReporter();

        return new DataReportSummaryDto(
                report.getId(),
                facility.getId(),
                facility.getName(),
                facility.getManagementType(),
                reporter.getDisplayName(),
                report.getCategory(),
                report.getDescription(),
                report.getTargetField(),
                report.getProposedValue(),
                report.getStatus(),
                report.getCreatedAt()
        );
    }

    public DataReportDetailDto toDetailDto(DataReport report) {
        Facility facility = report.getFacility();
        AppUser reporter = report.getReporter();
        AppUser reviewer = report.getReviewedBy();

        return new DataReportDetailDto(
                report.getId(),
                facility.getId(),
                facility.getName(),
                facility.getManagementType(),
                facility.getMaintenanceStatus(),
                facility.getOpeningHours(),
                OpeningHours.formatDays(facility.getOpeningHoursByDay()),
                reporter.getId(),
                reporter.getDisplayName(),
                report.getCategory(),
                report.getDescription(),
                report.getTargetField(),
                report.getProposedValue(),
                report.getStatus(),
                report.getRejectionReason(),
                reviewer != null ? reviewer.getId() : null,
                reviewer != null ? reviewer.getDisplayName() : null,
                report.getReviewedAt(),
                report.getCreatedAt()
        );
    }
}