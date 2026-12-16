package sportspot.weather.model;

import java.time.Instant;
import java.util.Objects;

public record WeatherHour(
        Instant timestampUtc,
        Double temperatureC,
        Double windSpeedMs,
        Double windGustMs,
        Double precipitationMmPerHour
) {
    public WeatherHour {
        Objects.requireNonNull(timestampUtc, "timestampUtc must not be null");
    }
}