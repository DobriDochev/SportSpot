package sportspot.weather.service;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import sportspot.weather.model.WeatherData;

import java.util.List;

@Service
public class WeatherService {

    private static final String API_KEY = System.getenv("WEATHER_API_KEY");
    private static final String BASE_URL = "https://api.openweathermap.org/data/2.5/weather";

    private final RestClient restClient;

    public WeatherService() {
        this.restClient = RestClient.create();
    }

    public WeatherData getWeatherData(final String city) {
        final OpenWeatherResponse response = restClient.get()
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
