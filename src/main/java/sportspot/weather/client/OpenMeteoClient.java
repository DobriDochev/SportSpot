package sportspot.weather.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import sportspot.weather.client.dto.OpenMeteoResponse;
import sportspot.weather.exception.WeatherIntegrationException;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherHour;
import sportspot.weather.service.WeatherProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Component
public class OpenMeteoClient implements WeatherProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenMeteoClient.class);
    private static final String HOURLY_VARIABLES =
            "temperature_2m,wind_speed_10m,wind_gusts_10m,precipitation";

    private final RestClient restClient;
    private final OpenMeteoProperties properties;
    private final Clock clock;

    @Autowired
    public OpenMeteoClient(
            @Qualifier("openMeteoRestClient") RestClient restClient,
            OpenMeteoProperties properties
    ) {
        this(restClient, properties, Clock.systemUTC());
    }

    OpenMeteoClient(RestClient restClient, OpenMeteoProperties properties, Clock clock) {
        this.restClient = restClient;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public WeatherForecast fetchFiveDayHourlyForecast(double latitude, double longitude) {
        validateCoordinates(latitude, longitude);

        OpenMeteoResponse response;
        try {
            response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/forecast")
                            .queryParam("latitude", latitude)
                            .queryParam("longitude", longitude)
                            .queryParam("hourly", HOURLY_VARIABLES)
                            .queryParam("forecast_days", properties.forecastDays())
                            .queryParam("temperature_unit", "celsius")
                            .queryParam("wind_speed_unit", "ms")
                            .queryParam("precipitation_unit", "mm")
                            .queryParam("timezone", "UTC")
                            .queryParam("timeformat", "iso8601")
                            .build())
                    .retrieve()
                    .body(OpenMeteoResponse.class);
        } catch (RestClientResponseException ex) {
            log.error("Open-Meteo HTTP error for coords ({}, {}): status={}, body={}",
                    latitude, longitude, ex.getStatusCode().value(), ex.getResponseBodyAsString());
            throw new WeatherIntegrationException(
                    "Open-Meteo API returned HTTP " + ex.getStatusCode().value(), ex);
        } catch (ResourceAccessException ex) {
            log.error("Open-Meteo network/timeout error for coords ({}, {}): {}",
                    latitude, longitude, ex.getMessage());
            throw new WeatherIntegrationException("Open-Meteo API is unreachable or timed out", ex);
        } catch (RestClientException ex) {
            log.error("Open-Meteo invalid response payload for coords ({}, {}): {}",
                    latitude, longitude, ex.getMessage());
            throw new WeatherIntegrationException("Failed to parse Open-Meteo API response", ex);
        }

        return mapToForecast(latitude, longitude, response);
    }

    private WeatherForecast mapToForecast(double latitude, double longitude, OpenMeteoResponse response) {
        if (response == null) {
            throw new WeatherIntegrationException("Open-Meteo API returned an empty response body");
        }
        if (Boolean.TRUE.equals(response.error())) {
            String reason = response.reason() != null ? response.reason() : "Unknown API error";
            log.error("Open-Meteo API error flag for coords ({}, {}): {}", latitude, longitude, reason);
            throw new WeatherIntegrationException("Open-Meteo API error: " + reason);
        }

        OpenMeteoResponse.Hourly hourly = response.hourly();
        if (hourly == null || hourly.time() == null || hourly.time().isEmpty()) {
            throw new WeatherIntegrationException("Open-Meteo response is missing hourly time series");
        }

        int size = hourly.time().size();
        validateSeriesSize("temperature_2m", hourly.temperature2m(), size);
        validateSeriesSize("wind_speed_10m", hourly.windSpeed10m(), size);
        validateSeriesSize("wind_gusts_10m", hourly.windGusts10m(), size);
        validateSeriesSize("precipitation", hourly.precipitation(), size);

        List<WeatherHour> hours = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            Instant timestampUtc = parseUtcTimestamp(hourly.time().get(i), i);
            hours.add(new WeatherHour(
                    timestampUtc,
                    getOrNull(hourly.temperature2m(), i),
                    getOrNull(hourly.windSpeed10m(), i),
                    getOrNull(hourly.windGusts10m(), i),
                    getOrNull(hourly.precipitation(), i)
            ));
        }

        return new WeatherForecast(latitude, longitude, Instant.now(clock), hours);
    }

    private static void validateCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Invalid latitude: " + latitude);
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Invalid longitude: " + longitude);
        }
    }

    private static void validateSeriesSize(String fieldName, List<?> values, int expectedSize) {
        if (values != null && values.size() != expectedSize) {
            throw new WeatherIntegrationException(
                    "Mismatched hourly array length for '" + fieldName + "': expected "
                            + expectedSize + ", got " + values.size());
        }
    }

    private static Instant parseUtcTimestamp(String rawTime, int index) {
        if (rawTime == null || rawTime.isBlank()) {
            throw new WeatherIntegrationException("Missing timestamp at hourly index " + index);
        }
        try {
            return LocalDateTime.parse(rawTime).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException ex) {
            throw new WeatherIntegrationException(
                    "Invalid ISO-8601 UTC timestamp '" + rawTime + "' at index " + index, ex);
        }
    }

    private static Double getOrNull(List<Double> values, int index) {
        return values == null ? null : values.get(index);
    }
}
