package sportspot.weather.model;

import java.util.List;
import java.util.Objects;

public record WeatherIntervalResult(
        WeatherStatus status,
        boolean forecastAvailable,
        boolean fromCache,
        String message,
        List<WeatherHour> hours
) {
    public WeatherIntervalResult {
        Objects.requireNonNull(status, "status must not be null");
        hours = hours == null ? List.of() : List.copyOf(hours);
    }
}