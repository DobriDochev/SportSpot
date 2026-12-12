package sportspot.booking;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import sportspot.common.exception.BusinessRuleException;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class CalendarOverlapIntegrationTest {

    @Autowired
    private PlayerBookingService playerBookingService;

    @Autowired
    private ExternalBlockService externalBlockService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID ownerId;
    private UUID playerId;
    private UUID facilityId;

    @BeforeEach
    void setUp() {
        ownerId = UUID.randomUUID();
        playerId = UUID.randomUUID();
        facilityId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app_user (id, email, password_hash, display_name, role, active) VALUES (?, ?, ?, ?, 'OWNER', true)",
                ownerId, "owner-" + ownerId + "@test.local", "hash", "Test Owner"
        );
        jdbcTemplate.update(
                "INSERT INTO app_user (id, email, password_hash, display_name, role, active) VALUES (?, ?, ?, ?, 'PLAYER', true)",
                playerId, "player-" + playerId + "@test.local", "hash", "Test Player"
        );
        jdbcTemplate.update(
                """
                INSERT INTO facility (
                    id, name, address, latitude, longitude, indoor,
                    management_type, owner_id, maintenance_status, active
                ) VALUES (?, ?, ?, 42.6977, 23.3219, false, 'MANAGED', ?, 'ACTIVE', true)
                """,
                facilityId, "Test Facility " + facilityId, "Test Address", ownerId
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        jdbcTemplate.update("DELETE FROM calendar_entry WHERE facility_id = ?", facilityId);
        jdbcTemplate.update("DELETE FROM facility WHERE id = ?", facilityId);
        jdbcTemplate.update("DELETE FROM app_user WHERE id IN (?, ?)", ownerId, playerId);
    }

    private void authenticateAs(UUID userId, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void concurrentBookingsForSameSlotAllowOnlyOneActiveEntry() throws Exception {
        Instant startAt = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Integer> attempt = () -> {
            authenticateAs(playerId, "PLAYER");
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                playerBookingService.createPendingBooking(facilityId, startAt, endAt);
                return 201;
            } catch (BusinessRuleException ex) {
                return ex.getStatus().value();
            } finally {
                SecurityContextHolder.clearContext();
            }
        };

        int status1;
        int status2;
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> f1 = pool.submit(attempt);
            Future<Integer> f2 = pool.submit(attempt);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            status1 = f1.get(10, TimeUnit.SECONDS);
            status2 = f2.get(10, TimeUnit.SECONDS);
        }

        List<Integer> results = List.of(status1, status2);
        assertTrue(results.contains(201));
        assertTrue(results.contains(HttpStatus.CONFLICT.value()));

        Integer activeCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM calendar_entry
                WHERE facility_id = ?
                  AND ((kind = 'BOOKING' AND status IN ('PENDING', 'CONFIRMED'))
                       OR (kind = 'EXTERNAL_BLOCK' AND status = 'ACTIVE'))
                """,
                Integer.class,
                facilityId
        );
        assertEquals(1, activeCount);
    }

    @Test
    void externalBlockPreventsOverlappingBookingWith409AndLeavesCalendarUnchanged() {
        Instant startAt = Instant.now().plus(4, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));

        authenticateAs(ownerId, "OWNER");
        externalBlockService.create(facilityId, startAt, endAt, "Резервация по телефон");
        SecurityContextHolder.clearContext();

        Integer countAfterBlock = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM calendar_entry WHERE facility_id = ?",
                Integer.class,
                facilityId
        );
        assertEquals(1, countAfterBlock);

        authenticateAs(playerId, "PLAYER");
        HttpStatus conflictStatus = null;
        String errorCode = null;
        try {
            playerBookingService.createPendingBooking(facilityId, startAt, endAt);
        } catch (BusinessRuleException ex) {
            conflictStatus = ex.getStatus();
            errorCode = ex.getCode();
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertEquals(HttpStatus.CONFLICT, conflictStatus);
        assertEquals("CALENDAR_OVERLAP", errorCode);

        Integer countAfterConflict = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM calendar_entry WHERE facility_id = ?",
                Integer.class,
                facilityId
        );
        assertEquals(countAfterBlock, countAfterConflict);
    }

    @Test
    void rejectedAndExpiredEntriesDoNotBlockNewBooking() {
        Instant startAt = Instant.now().plus(6, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));

        jdbcTemplate.update(
                """
                INSERT INTO calendar_entry (
                    id, facility_id, created_by, kind, start_at, end_at, status, expires_at
                ) VALUES (?, ?, ?, 'BOOKING', ?, ?, 'REJECTED', ?)
                """,
                UUID.randomUUID(), facilityId, playerId,
                Timestamp.from(startAt),
                Timestamp.from(endAt),
                Timestamp.from(startAt)
        );
        jdbcTemplate.update(
                """
                INSERT INTO calendar_entry (
                    id, facility_id, created_by, kind, start_at, end_at, status, expires_at
                ) VALUES (?, ?, ?, 'BOOKING', ?, ?, 'EXPIRED', ?)
                """,
                UUID.randomUUID(), facilityId, playerId,
                Timestamp.from(startAt),
                Timestamp.from(endAt),
                Timestamp.from(startAt.minusSeconds(60))
        );

        authenticateAs(playerId, "PLAYER");
        try {
            var created = playerBookingService.createPendingBooking(facilityId, startAt, endAt);
            assertEquals("PENDING", created.getStatus());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
