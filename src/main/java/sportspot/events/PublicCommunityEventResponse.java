package sportspot.events;

import java.time.Instant;

public record PublicCommunityEventResponse(
        String title,
        String sportName,
        String sportCode,
        String facilityName,
        String facilityAddress,
        boolean indoor,
        Instant startAt,
        Instant endAt,
        String eventStatus,
        boolean active,
        WeatherStatusSummary weather
) {
    public record WeatherStatusSummary(
            boolean available,
            Double temperature,
            Double windSpeedKph,
            Boolean isRaining,
            String summary
    ) {
    }
}
