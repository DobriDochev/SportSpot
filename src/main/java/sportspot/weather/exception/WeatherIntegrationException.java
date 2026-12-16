package sportspot.weather.exception;

public class WeatherIntegrationException extends RuntimeException {

    public WeatherIntegrationException(String message) {
        super(message);
    }

    public WeatherIntegrationException(String message, Throwable cause) {
        super(message, cause);
    }
}