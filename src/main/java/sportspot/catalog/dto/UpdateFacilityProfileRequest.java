package sportspot.catalog.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import sportspot.catalog.entity.OpeningHours;

import java.time.DayOfWeek;
import java.util.Map;

public record UpdateFacilityProfileRequest(
        @Size(max = 2000, message = "Описанието може да е най-много 2000 символа")
        String description,

        @NotBlank(message = "Настилката е задължителна")
        @Size(max = 100, message = "Настилката може да е най-много 100 символа")
        String surface,

        @NotEmpty(message = "Работното време по дни е задължително")
        Map<DayOfWeek, String> openingHoursByDay,

        @NotBlank(message = "Оперативният статус е задължителен")
        @Size(max = 50, message = "Оперативният статус може да е най-много 50 символа")
        String maintenanceStatus
) {
    @AssertTrue(message = "Оперативният статус трябва да бъде ACTIVE или UNDER_MAINTENANCE")
    public boolean isValidMaintenanceStatus() {
        if (maintenanceStatus == null) {
            return false;
        }
        String normalized = maintenanceStatus.trim().toUpperCase();
        return "ACTIVE".equals(normalized) || "UNDER_MAINTENANCE".equals(normalized);
    }

    @AssertTrue(message = "Невалиден формат или времеви интервал в работното време по дни (очаква се HH:mm-HH:mm с начален час преди крайния или CLOSED)")
    public boolean isValidOpeningHours() {
        return OpeningHours.isValid(openingHoursByDay);
    }
}
