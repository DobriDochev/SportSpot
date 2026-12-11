package sportspot.catalog.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import sportspot.common.validation.TextCharacters;

public record OwnerFacilityUpdate(
        @Size(max = 200) @Pattern(regexp = "(?s).*\\S.*") @TextCharacters String name,
        @Size(max = 300) @TextCharacters String address,
        @Size(max = 100) @TextCharacters String surface,
        @Size(max = 200) @TextCharacters(multiline = true) String openingHours,
        @Size(max = 50) @Pattern(regexp = "(?s).*\\S.*") @TextCharacters String maintenanceStatus
) {
    @JsonAnySetter
    void rejectUnsupportedField(String field, Object value) {
        throw new IllegalArgumentException("Unsupported facility update field: " + field);
    }
}
