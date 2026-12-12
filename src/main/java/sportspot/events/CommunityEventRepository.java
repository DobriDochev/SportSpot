package sportspot.events;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CommunityEventRepository extends JpaRepository<CommunityEvent, UUID> {

    Optional<CommunityEvent> findByInviteTokenHash(String inviteTokenHash);

    @Modifying
    @Query("""
            UPDATE CommunityEvent e
               SET e.active = false,
                   e.status = :expiredStatus
             WHERE e.active = true
               AND e.status = :activeStatus
               AND (e.endAt <= :now OR (e.expiresAt IS NOT NULL AND e.expiresAt <= :now))
            """)
    int deactivateExpiredEvents(@Param("now") Instant now,
                                @Param("activeStatus") String activeStatus,
                                @Param("expiredStatus") String expiredStatus);
}
