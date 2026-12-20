package sportspot.booking;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CalendarEntryRepository extends JpaRepository<CalendarEntry, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CalendarEntry e where e.id = :id and e.kind = 'BOOKING'")
    Optional<CalendarEntry> findBookingForUpdate(@Param("id") UUID id);

    @Modifying
    @Query("""
            delete from CalendarEntry e
            where e.id = :id and e.facilityId = :facilityId
              and e.kind = 'EXTERNAL_BLOCK' and e.status = 'ACTIVE'
            """)
    int deleteActiveExternalBlock(@Param("facilityId") UUID facilityId, @Param("id") UUID id);

    @Modifying
    @Query("""
            update CalendarEntry e set e.status = 'EXPIRED'
            where e.kind = 'BOOKING' and e.status = 'PENDING'
              and (e.expiresAt <= :now or e.startAt <= :now)
            """)
    int expirePendingBookings(@Param("now") Instant now);

    List<CalendarEntry> findAllByFacilityIdOrderByStartAtAsc(UUID facilityId);

    @Query("""
            select e from CalendarEntry e
            where e.facilityId = :facilityId
              and e.startAt < :endAt
              and e.endAt > :startAt
            order by e.startAt asc
            """)
    List<CalendarEntry> findOverlappingEntries(
            @Param("facilityId") UUID facilityId,
            @Param("startAt") Instant startAt,
            @Param("endAt") Instant endAt
    );
    @Query("""
            select e from CalendarEntry e
            where e.facilityId in :facilityIds
              and e.kind = 'BOOKING'
              and e.status = 'PENDING'
              and (e.expiresAt is null or e.expiresAt > :now)
            order by e.startAt asc
            """)
    List<CalendarEntry> findActivePendingBookingsByFacilityIds(
            @Param("facilityIds") List<UUID> facilityIds,
            @Param("now") Instant now
    );
    @Query("""
            select e from CalendarEntry e
            where e.facilityId in :facilityIds
              and e.startAt < :endAt
              and e.endAt > :startAt
            order by e.startAt asc
            """)
    List<CalendarEntry> findOverlappingEntriesByFacilityIds(
            @Param("facilityIds") java.util.Collection<UUID> facilityIds,
            @Param("startAt") Instant startAt,
            @Param("endAt") Instant endAt
    );
}
