package sportspot.weather.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import sportspot.weather.exception.WeatherIntegrationException;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherHour;

import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenMeteoClientTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-06-07T00:00:00Z");

    private MockRestServiceServer mockServer;
    private OpenMeteoClient client;

    @BeforeEach
    void setUp() {
        OpenMeteoProperties properties = new OpenMeteoProperties(
                "https://api.open-meteo.com",
                5,
                Duration.ofSeconds(3),
                Duration.ofSeconds(5)
        );
        RestClient.Builder builder = RestClient.builder().baseUrl(properties.baseUrl());
        this.mockServer = MockRestServiceServer.bindTo(builder).build();
        this.client = new OpenMeteoClient(builder.build(), properties, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
    }

    @Test
    void fetchFiveDayHourlyForecast_success_mapsCoordinatesParamsAndHours() {
        String json = """
                {
                  "latitude": 42.6875,
                  "longitude": 23.3125,
                  "utc_offset_seconds": 0,
                  "timezone": "UTC",
                  "hourly": {
                    "time": ["2026-06-07T10:00", "2026-06-07T11:00"],
                    "temperature_2m": [21.0, null],
                    "wind_speed_10m": [3.2, 5.2],
                    "wind_gusts_10m": [4.8, 7.1],
                    "precipitation": [0.0, 0.4]
                  }
                }
                """;

        mockServer.expect(requestTo(containsString("/v1/forecast")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("latitude", "42.6977"))
                .andExpect(queryParam("longitude", "23.3219"))
                .andExpect(queryParam("hourly", "temperature_2m,wind_speed_10m,wind_gusts_10m,precipitation"))
                .andExpect(queryParam("forecast_days", "5"))
                .andExpect(queryParam("temperature_unit", "celsius"))
                .andExpect(queryParam("wind_speed_unit", "ms"))
                .andExpect(queryParam("precipitation_unit", "mm"))
                .andExpect(queryParam("timezone", "UTC"))
                .andExpect(queryParam("timeformat", "iso8601"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        WeatherForecast forecast = client.fetchFiveDayHourlyForecast(42.6977, 23.3219);

        mockServer.verify();
        assertThat(forecast.requestedLatitude()).isEqualTo(42.6977);
        assertThat(forecast.requestedLongitude()).isEqualTo(23.3219);
        assertThat(forecast.fetchedAtUtc()).isEqualTo(FIXED_NOW);
        assertThat(forecast.hours()).containsExactly(
                new WeatherHour(Instant.parse("2026-06-07T10:00:00Z"), 21.0, 3.2, 4.8, 0.0),
                new WeatherHour(Instant.parse("2026-06-07T11:00:00Z"), null, 5.2, 7.1, 0.4)
        );
    }

    @Test
    void fetchFiveDayHourlyForecast_serverError_throwsWeatherIntegrationException() {
        mockServer.expect(requestTo(containsString("/v1/forecast")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("Service Unavailable"));

        assertThatThrownBy(() -> client.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .isInstanceOf(WeatherIntegrationException.class)
                .hasMessageContaining("503");
    }

    @Test
    void fetchFiveDayHourlyForecast_apiErrorFlag_throwsWeatherIntegrationException() {
        String json = """
                {
                  "error": true,
                  "reason": "Latitude must be in range of -90 to 90°."
                }
                """;

        mockServer.expect(requestTo(containsString("/v1/forecast")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .isInstanceOf(WeatherIntegrationException.class)
                .hasMessageContaining("Latitude must be in range");
    }

    @Test
    void fetchFiveDayHourlyForecast_invalidJson_throwsWeatherIntegrationException() {
        mockServer.expect(requestTo(containsString("/v1/forecast")))
                .andRespond(withSuccess("{not-valid-json", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .isInstanceOf(WeatherIntegrationException.class);
    }

    @Test
    void fetchFiveDayHourlyForecast_mismatchedArrayLengths_throwsWeatherIntegrationException() {
        String json = """
                {
                  "hourly": {
                    "time": ["2026-06-07T10:00", "2026-06-07T11:00"],
                    "temperature_2m": [21.0],
                    "wind_speed_10m": [3.2, 5.2],
                    "wind_gusts_10m": [4.8, 7.1],
                    "precipitation": [0.0, 0.4]
                  }
                }
                """;

        mockServer.expect(requestTo(containsString("/v1/forecast")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .isInstanceOf(WeatherIntegrationException.class)
                .hasMessageContaining("Mismatched hourly array length");
    }

    @Test
    void fetchFiveDayHourlyForecast_networkTimeout_throwsWeatherIntegrationException() {
        mockServer.expect(requestTo(containsString("/v1/forecast")))
                .andRespond(request -> {
                    throw new ResourceAccessException("I/O error", new SocketTimeoutException("Read timed out"));
                });

        assertThatThrownBy(() -> client.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .isInstanceOf(WeatherIntegrationException.class)
                .hasMessageContaining("unreachable or timed out");
    }

    @Test
    void fetchFiveDayHourlyForecast_invalidCoordinates_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> client.fetchFiveDayHourlyForecast(95.0, 23.32))
                .isInstanceOf(IllegalArgumentException.class);
    }
}