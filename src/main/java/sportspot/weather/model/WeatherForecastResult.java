package sportspot.weather.model;

import java.util.Objects;

public record WeatherForecastResult(
        WeatherStatus status,
        boolean forecastAvailable,
        boolean fromCache,
        String message,
        WeatherForecast forecast
) {
    public WeatherForecastResult {
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(forecast, "forecast must not be null");
    }
}