package sportspot.weather.service;

import sportspot.weather.model.WeatherForecast;

public interface WeatherProvider {
    WeatherForecast fetchFiveDayHourlyForecast(double latitude, double longitude);
}