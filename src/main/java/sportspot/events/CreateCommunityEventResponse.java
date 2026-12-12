package sportspot.events;

import java.time.Instant;
import java.util.UUID;

public record CreateCommunityEventResponse(
        UUID id,
        UUID facilityId,
        UUID sportId,
        String title,
        Instant startAt,
        Instant endAt,
        String status,
        boolean active,
        String inviteToken,
        String invitePath,
        Instant expiresAt
) {
}
