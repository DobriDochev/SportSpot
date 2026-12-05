package sportspot.catalog.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

public record FacilityFilterRequest(
        @Size(max = 50, message = "Кодът или името на спорта е твърде дълъг")
        String sport,

        Boolean indoor,

        @DecimalMin(value = "-90.0", message = "Невалидна географска ширина")
        @DecimalMax(value = "90.0", message = "Невалидна географска ширина")
        Double lat,

        @DecimalMin(value = "-180.0", message = "Невалидна географска дължина")
        @DecimalMax(value = "180.0", message = "Невалидна географска дължина")
        Double lon
) {
}