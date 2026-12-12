package sportspot.events;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record CreateCommunityEventRequest(
        @NotNull UUID facilityId,
        @NotNull UUID sportId,
        @Size(max = 160) String title,
        @NotNull Instant startAt,
        @NotNull Instant endAt,
        Instant expiresAt
) {
}
