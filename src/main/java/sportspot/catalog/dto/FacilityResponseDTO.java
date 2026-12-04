package sportspot.catalog.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FacilityResponseDTO {
    @NotBlank(message = "Името на спортния обект е задължително")
    @Size(max = 200, message = "Името може да е най-много 200 символа")
    private String name;

    @Size(max = 300, message = "Адресът може да е най-много 300 символа")
    private String address;

    @NotNull(message = "Географската ширина е задължителна")
    @DecimalMin(value = "-90.0", message = "Невалидна географска ширина")
    @DecimalMax(value = "90.0", message = "Невалидна географска ширина")
    private Double latitude;

    @NotNull(message = "Географската дължина е задължителна")
    @DecimalMin(value = "-180.0", message = "Невалидна географска дължина")
    @DecimalMax(value = "180.0", message = "Невалидна географска дължина")
    private Double longitude;

    @NotNull(message = "Трябва да се посочи дали обектът е закрит или открит")
    private Boolean indoor;

    @NotBlank(message = "Типът на управление е задължителен")
    @Pattern(regexp = "PUBLIC|MANAGED", message = "Типът на управление трябва да е PUBLIC или MANAGED")
    private String managementType;

    private UUID ownerId;

    @Size(max = 100, message = "Настилката може да е най-много 100 символа")
    private String surface;

    @Size(max = 200, message = "Работното време може да е най-много 200 символа")
    private String openingHours;

    @NotEmpty(message = "Трябва да е избран поне един спорт")
    private Set<UUID> sportIds;
}
