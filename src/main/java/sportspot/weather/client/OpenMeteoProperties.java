package sportspot.weather.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "sportspot.weather.open-meteo")
public record OpenMeteoProperties(
        String baseUrl,
        int forecastDays,
        Duration connectTimeout,
        Duration readTimeout
) {
    public OpenMeteoProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://api.open-meteo.com";
        }
        if (forecastDays <= 0 || forecastDays > 5) {
            forecastDays = 5;
        }
        if (connectTimeout == null) {
            connectTimeout = Duration.ofSeconds(3);
        }
        if (readTimeout == null) {
            readTimeout = Duration.ofSeconds(5);
        }
    }
}