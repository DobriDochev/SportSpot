package sportspot.weather.model;

import java.util.List;
import java.util.Objects;

public record IntervalWeatherScore(
        SportType sport,
        SuitabilityStatus status,
        Double scorePercent,
        boolean recommendIndoor,
        List<String> riskFactors,
        List<String> fallbackNotes,
        String explanation,
        List<HourlyWeatherScore> hourlyBreakdown
) {
    public IntervalWeatherScore {
        Objects.requireNonNull(sport, "sport must not be null");
        Objects.requireNonNull(status, "status must not be null");
        riskFactors = riskFactors == null ? List.of() : List.copyOf(riskFactors);
        fallbackNotes = fallbackNotes == null ? List.of() : List.copyOf(fallbackNotes);
        hourlyBreakdown = hourlyBreakdown == null ? List.of() : List.copyOf(hourlyBreakdown);
    }
}