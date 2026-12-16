package sportspot.weather.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import sportspot.weather.model.WeatherData;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherHour;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Service
public class WeatherService {

    private static final String API_KEY = System.getenv("WEATHER_API_KEY");
    private static final String BASE_URL = "https://api.openweathermap.org/data/2.5/weather";

    private final WeatherProvider weatherProvider;
    private final RestClient legacyRestClient;

    @Autowired
    public WeatherService(WeatherProvider weatherProvider) {
        this.weatherProvider = weatherProvider;
        this.legacyRestClient = RestClient.create();
    }

    public WeatherForecast getFiveDayForecast(double latitude, double longitude) {
        return weatherProvider.fetchFiveDayHourlyForecast(latitude, longitude);
    }

    public List<WeatherHour> getHourlyForecastForInterval(
            double latitude,
            double longitude,
            Instant startUtc,
            Instant endUtc
    ) {
        Objects.requireNonNull(startUtc, "startUtc must not be null");
        Objects.requireNonNull(endUtc, "endUtc must not be null");
        if (!endUtc.isAfter(startUtc)) {
            throw new IllegalArgumentException("endUtc must be after startUtc");
        }

        Instant firstHour = startUtc.truncatedTo(ChronoUnit.HOURS);
        WeatherForecast forecast = getFiveDayForecast(latitude, longitude);

        return forecast.hours().stream()
                .filter(hour -> !hour.timestampUtc().isBefore(firstHour)
                        && hour.timestampUtc().isBefore(endUtc))
                .toList();
    }

    /**
     * @deprecated Legacy OpenWeatherMap prototype kept temporarily for WeatherController compatibility.
     */
    @Deprecated(forRemoval = true)
    public WeatherData getWeatherData(final String city) {
        final OpenWeatherResponse response = legacyRestClient.get()
                .uri(BASE_URL + "?q={city}&appid={key}&units=metric", city, API_KEY)
                .retrieve()
                .body(OpenWeatherResponse.class);

        if (response == null) {
            throw new RuntimeException("Неуспешно извличане на данните за времето");
        }

        final double temp = response.main().temp();
        final double windKph = response.wind().speed() * 3.6;
        final boolean isRaining = response.weather().stream().anyMatch(w -> w.main().equalsIgnoreCase("Rain"));
        return new WeatherData(temp, windKph, isRaining);
    }

    private record OpenWeatherResponse(MainData main, WindData wind, List<WeatherDesc> weather) {}
    private record MainData(double temp) {}
    private record WindData(double speed) {}
    private record WeatherDesc(String main) {}
}
