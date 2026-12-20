package sportspot.events;

import java.time.Instant;
import java.util.List;

public record PublicCommunityEventResponse(
        String title,
        String sportName,
        String sportCode,
        String facilityName,
        String facilityAddress,
        double latitude,
        double longitude,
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
            String summary,
            String status,
            Double scorePercent,
            List<String> riskFactors
    ) {
        public WeatherStatusSummary {
            riskFactors = riskFactors == null ? List.of() : List.copyOf(riskFactors);
        }
    }
}