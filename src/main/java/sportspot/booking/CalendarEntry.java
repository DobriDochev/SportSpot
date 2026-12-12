package sportspot.booking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "calendar_entry")
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CalendarEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "facility_id", nullable = false)
    private UUID facilityId;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "external_reference", length = 255)
    private String externalReference;

    @Column(nullable = false)
    private String kind;

    @Column(nullable = false)
    private String status;

    @Column(name = "expires_at")
    private Instant expiresAt;

    public static CalendarEntry externalBlock(UUID facilityId, UUID ownerId, Instant startAt, Instant endAt,
                                               String externalReference) {
        var entry = new CalendarEntry();
        entry.facilityId = facilityId;
        entry.createdBy = ownerId;
        entry.startAt = startAt;
        entry.endAt = endAt;
        entry.externalReference = externalReference;
        entry.kind = "EXTERNAL_BLOCK";
        entry.status = "ACTIVE";
        return entry;
    }
  

    public static CalendarEntry pendingBooking(UUID facilityId, UUID playerId, Instant startAt, Instant endAt,
                                               Instant expiresAt) {
        var entry = new CalendarEntry();
        entry.facilityId = facilityId;
        entry.createdBy = playerId;
        entry.startAt = startAt;
        entry.endAt = endAt;
        entry.kind = "BOOKING";
        entry.status = "PENDING";
        entry.expiresAt = expiresAt;
        return entry;
    }

    public void decide(BookingDecision decision) {
        status = decision.name();
    }
}
