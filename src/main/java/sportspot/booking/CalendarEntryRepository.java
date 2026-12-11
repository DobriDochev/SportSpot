package sportspot.booking;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
