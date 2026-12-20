package sportspot.catalog.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import sportspot.catalog.entity.OpeningHours;
import sportspot.common.validation.TextCharacters;

public record OwnerFacilityUpdate(
        @Size(max = 200) @Pattern(regexp = "(?s).*\\S.*") @TextCharacters String name,
        @Size(max = 300) @TextCharacters String address,
        @Size(max = 100) @TextCharacters String surface,
        @Size(max = 200) String openingHours,
        @Size(max = 50) @Pattern(regexp = "(?s).*\\S.*") @TextCharacters String maintenanceStatus
) {
    @AssertTrue
    public boolean isOpeningHoursValid() {
        return openingHours == null || OpeningHours.isValid(openingHours);
    }

    @JsonAnySetter
    void rejectUnsupportedField(String field, Object value) {
        throw new IllegalArgumentException("Unsupported facility update field: " + field);
    }
}
