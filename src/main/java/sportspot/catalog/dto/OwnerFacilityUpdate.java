package sportspot.catalog.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OwnerFacilityUpdate(
        @Size(max = 200) @Pattern(regexp = "(?s).*\\S.*") String name,
        @Size(max = 300) String address,
        @Size(max = 100) String surface,
        @Size(max = 200) String openingHours,
        @Size(max = 50) @Pattern(regexp = "(?s).*\\S.*") String maintenanceStatus
) {
    @JsonAnySetter
    void rejectUnsupportedField(String field, Object value) {
        throw new IllegalArgumentException("Unsupported facility update field: " + field);
    }
}
