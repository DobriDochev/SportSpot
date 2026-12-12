package sportspot.booking;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record FacilityCalendarResponse(
        UUID facilityId,
        String openingHours,
        Instant from,
        Instant to,
        List<BusySlotDto> busySlots,
        List<FreeSlotDto> freeSlots
) {
    public record BusySlotDto(
            Instant startAt,
            Instant endAt,
            String kind,
            String status
    ) {
    }

    public record FreeSlotDto(
            Instant startAt,
            Instant endAt,
            long durationMinutes
    ) {
    }
}
