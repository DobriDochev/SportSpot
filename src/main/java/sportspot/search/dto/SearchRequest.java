package sportspot.search.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record SearchRequest(
        String sport,
        UUID sportId,
        LocalDate date,
        LocalTime startTime,
        Integer durationMinutes,
        String district,
        Double latitude,
        Double longitude
) {
    public SearchRequest(
            String sport,
            LocalDate date,
            LocalTime startTime,
            Integer durationMinutes,
            String district,
            Double latitude,
            Double longitude
    ) {
        this(sport, null, date, startTime, durationMinutes, district, latitude, longitude);
    }
}