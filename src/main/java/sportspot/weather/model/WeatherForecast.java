package sportspot.weather.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record WeatherForecast(
        double requestedLatitude,
        double requestedLongitude,
        Instant fetchedAtUtc,
        List<WeatherHour> hours
) {
    public WeatherForecast {
        Objects.requireNonNull(fetchedAtUtc, "fetchedAtUtc must not be null");
        hours = hours == null ? List.of() : List.copyOf(hours);
    }
}