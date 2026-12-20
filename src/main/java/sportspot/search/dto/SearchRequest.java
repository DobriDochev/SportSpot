package sportspot.search.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record SearchRequest(
        @Size(max = 100) String sport,
        UUID sportId,
        Instant startAt,
        LocalDate date,
        LocalTime startTime,
        @NotNull @Min(30) @Max(480) Integer durationMinutes,
        @Size(max = 100) String district,
        Double latitude,
        Double longitude
) {
    public SearchRequest(
            String sport,
            UUID sportId,
            LocalDate date,
            LocalTime startTime,
            Integer durationMinutes,
            String district,
            Double latitude,
            Double longitude
    ) {
        this(sport, sportId, null, date, startTime, durationMinutes, district, latitude, longitude);
    }

    public SearchRequest(
            String sport,
            LocalDate date,
            LocalTime startTime,
            Integer durationMinutes,
            String district,
            Double latitude,
            Double longitude
    ) {
        this(sport, null, null, date, startTime, durationMinutes, district, latitude, longitude);
    }
}