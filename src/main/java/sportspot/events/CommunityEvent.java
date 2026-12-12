package sportspot.events;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "community_event")
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityEvent {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    @Id
    private UUID id;

    @Column(name = "facility_id", nullable = false)
    private UUID facilityId;

    @Column(name = "sport_id", nullable = false)
    private UUID sportId;

    @Column(name = "organizer_id", nullable = false)
    private UUID organizerId;

    @Column(name = "title", length = 160)
    private String title;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "invite_token_hash", nullable = false, unique = true, length = 64)
    private String inviteTokenHash;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static CommunityEvent create(UUID facilityId,
                                        UUID sportId,
                                        UUID organizerId,
                                        String title,
                                        Instant startAt,
                                        Instant endAt,
                                        String inviteTokenHash,
                                        Instant expiresAt,
                                        Instant now) {
        CommunityEvent event = new CommunityEvent();
        event.id = UUID.randomUUID();
        event.facilityId = Objects.requireNonNull(facilityId);
        event.sportId = Objects.requireNonNull(sportId);
        event.organizerId = Objects.requireNonNull(organizerId);
        event.title = title;
        event.startAt = Objects.requireNonNull(startAt);
        event.endAt = Objects.requireNonNull(endAt);
        event.inviteTokenHash = Objects.requireNonNull(inviteTokenHash);
        event.status = STATUS_ACTIVE;
        event.active = true;
        event.expiresAt = expiresAt;
        event.createdAt = Objects.requireNonNull(now);
        return event;
    }

    public boolean isExpiredAt(Instant now) {
        if (!active || !STATUS_ACTIVE.equals(status)) {
            return true;
        }
        if (expiresAt != null && !now.isBefore(expiresAt)) {
            return true;
        }
        return !now.isBefore(endAt);
    }

    public void markExpiredOrInactive() {
        this.active = false;
        if (STATUS_ACTIVE.equals(this.status)) {
            this.status = STATUS_EXPIRED;
        }
    }
}
