package sportspot.weather.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sportspot.weather.exception.WeatherIntegrationException;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherHour;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeatherServiceTest {

    @Mock
    private WeatherProvider weatherProvider;

    @InjectMocks
    private WeatherService weatherService;

    @Test
    void getHourlyForecastForInterval_filtersMatchingHours() {
        WeatherHour h17 = new WeatherHour(Instant.parse("2026-11-22T17:00:00Z"), 18.0, 2.0, 3.0, 0.0);
        WeatherHour h18 = new WeatherHour(Instant.parse("2026-11-22T18:00:00Z"), 17.5, 2.5, 4.0, 0.0);
        WeatherHour h19 = new WeatherHour(Instant.parse("2026-11-22T19:00:00Z"), 16.0, 3.0, 5.0, 0.0);
        WeatherHour h20 = new WeatherHour(Instant.parse("2026-11-22T20:00:00Z"), 15.0, 3.5, 5.5, 0.0);

        WeatherForecast forecast = new WeatherForecast(
                42.6977, 23.3219, Instant.now(), List.of(h17, h18, h19, h20));
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219)).thenReturn(forecast);

        List<WeatherHour> result = weatherService.getHourlyForecastForInterval(
                42.6977,
                23.3219,
                Instant.parse("2026-11-22T18:00:00Z"),
                Instant.parse("2026-11-22T20:00:00Z")
        );

        assertThat(result).containsExactly(h18, h19);
        verify(weatherProvider).fetchFiveDayHourlyForecast(42.6977, 23.3219);
    }

    @Test
    void getFiveDayForecast_propagatesWeatherIntegrationException() {
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenThrow(new WeatherIntegrationException("API down"));

        assertThatThrownBy(() -> weatherService.getFiveDayForecast(42.6977, 23.3219))
                .isInstanceOf(WeatherIntegrationException.class);
    }
}