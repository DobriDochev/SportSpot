package sportspot.weather.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenMeteoResponse(
        Double latitude,
        Double longitude,
        @JsonProperty("utc_offset_seconds") Integer utcOffsetSeconds,
        String timezone,
        Boolean error,
        String reason,
        @JsonProperty("hourly_units") HourlyUnits hourlyUnits,
        Hourly hourly
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record HourlyUnits(
            String time,
            @JsonProperty("temperature_2m") String temperature2m,
            @JsonProperty("wind_speed_10m") String windSpeed10m,
            @JsonProperty("wind_gusts_10m") String windGusts10m,
            String precipitation
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hourly(
            List<String> time,
            @JsonProperty("temperature_2m") List<Double> temperature2m,
            @JsonProperty("wind_speed_10m") List<Double> windSpeed10m,
            @JsonProperty("wind_gusts_10m") List<Double> windGusts10m,
            List<Double> precipitation
    ) {
    }
}