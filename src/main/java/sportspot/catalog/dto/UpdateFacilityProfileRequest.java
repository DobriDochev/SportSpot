package sportspot.catalog.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private static final Pattern INTERVAL_PATTERN =
            Pattern.compile("^\\s*(\\d{1,2}:\\d{2})\\s*-\\s*(\\d{1,2}:\\d{2})\\s*$");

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
        if (openingHoursByDay == null || openingHoursByDay.isEmpty()) {
            return false;
        }
        for (Map.Entry<DayOfWeek, String> entry : openingHoursByDay.entrySet()) {
            if (entry.getKey() == null) {
                return false;
            }
            String value = entry.getValue();
            if (value == null || value.isBlank()) {
                return false;
            }
            String trimmed = value.trim();
            if ("CLOSED".equalsIgnoreCase(trimmed)) {
                continue;
            }
            Matcher matcher = INTERVAL_PATTERN.matcher(trimmed);
            if (!matcher.matches()) {
                return false;
            }
            try {
                LocalTime start = LocalTime.parse(normalizeTime(matcher.group(1)));
                LocalTime end = LocalTime.parse(normalizeTime(matcher.group(2)));
                if (!start.isBefore(end)) {
                    return false;
                }
            } catch (DateTimeParseException ex) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeTime(String raw) {
        return raw.length() == 4 ? "0" + raw : raw;
    }
}