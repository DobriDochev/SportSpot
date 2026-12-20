package sportspot.reports.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import sportspot.catalog.entity.OpeningHours;

import java.time.DayOfWeek;
import java.util.Map;

public record UpdateReportedFacilityRequest(
        Map<DayOfWeek, String> openingHoursByDay,

        @Pattern(regexp = "ACTIVE|UNDER_MAINTENANCE",
                message = "Състоянието трябва да бъде ACTIVE или UNDER_MAINTENANCE")
        String maintenanceStatus
) {
    @AssertTrue(message = "Посочете работно време или състояние на поддръжка")
    public boolean isChangePresent() {
        return openingHoursByDay != null || maintenanceStatus != null;
    }

    @AssertTrue(message = "Работното време по дни трябва да е във формат HH:mm-HH:mm с начален час преди крайния или CLOSED")
    public boolean isOpeningHoursValid() {
        return openingHoursByDay == null || OpeningHours.isValid(openingHoursByDay);
    }
}
