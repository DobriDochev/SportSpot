package sportspot.weather.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record HourlyWeatherScore(
        Instant timestampUtc,
        double scorePercent,
        double temperatureFactor,
        double windFactor,
        double precipitationFactor,
        boolean hasCriticalVeto,
        SuitabilityStatus status,
        List<String> riskFactors,
        List<String> fallbackNotes
) {
    public HourlyWeatherScore {
        Objects.requireNonNull(timestampUtc, "timestampUtc must not be null");
        Objects.requireNonNull(status, "status must not be null");
        riskFactors = riskFactors == null ? List.of() : List.copyOf(riskFactors);
        fallbackNotes = fallbackNotes == null ? List.of() : List.copyOf(fallbackNotes);
    }
}