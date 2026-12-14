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
import sportspot.config.LifecycleScheduler;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class CalendarOverlapIntegrationTest {

    @Autowired
    private PlayerBookingService playerBookingService;

    @Autowired
    private BookingDecisionService bookingDecisionService;

    @Autowired
    private ExternalBlockService externalBlockService;

    @Autowired
    private PublicCalendarService publicCalendarService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private LifecycleScheduler lifecycleScheduler;

    private UUID ownerId;
    private UUID playerId;
    private UUID player2Id;
    private UUID facilityId;

    private String ownerEmail;
    private String playerEmail;
    private String player2Email;

    @BeforeEach
    void setUp() {
        ownerId = UUID.randomUUID();
        playerId = UUID.randomUUID();
        player2Id = UUID.randomUUID();
        facilityId = UUID.randomUUID();

        ownerEmail = "owner-" + ownerId + "@test.local";
        playerEmail = "player-" + playerId + "@test.local";
        player2Email = "player2-" + player2Id + "@test.local";

        jdbcTemplate.update(
                "INSERT INTO app_user (id, email, password_hash, display_name, role, active) VALUES (?, ?, ?, ?, 'OWNER', true)",
                ownerId, ownerEmail, "hash", "Test Owner"
        );
        jdbcTemplate.update(
                "INSERT INTO app_user (id, email, password_hash, display_name, role, active) VALUES (?, ?, ?, ?, 'PLAYER', true)",
                playerId, playerEmail, "hash", "Test Player"
        );
        jdbcTemplate.update(
                "INSERT INTO app_user (id, email, password_hash, display_name, role, active) VALUES (?, ?, ?, ?, 'PLAYER', true)",
                player2Id, player2Email, "hash", "Test Player 2"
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
        jdbcTemplate.update("DELETE FROM community_event WHERE facility_id = ?", facilityId);
        jdbcTemplate.update("DELETE FROM calendar_entry WHERE facility_id = ?", facilityId);
        jdbcTemplate.update("DELETE FROM facility WHERE id = ?", facilityId);
        jdbcTemplate.update("DELETE FROM app_user WHERE id IN (?, ?, ?)", ownerId, playerId, player2Id);
    }

    private void authenticateAs(String email, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                email,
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
            authenticateAs(playerEmail, "PLAYER");
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                playerBookingService.createPendingBooking(facilityId, startAt, endAt);
                return 201;
            } catch (BusinessRuleException ex) {
                System.err.println("Concurrent booking BusinessRuleException: status=" + ex.getStatus()
                        + ", code=" + ex.getCode() + ", message=" + ex.getMessage());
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
        assertTrue(results.contains(201), "Expected 201 in results, got: " + results);
        assertTrue(results.contains(HttpStatus.CONFLICT.value()), "Expected 409 in results, got: " + results);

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

        authenticateAs(ownerEmail, "OWNER");
        externalBlockService.create(facilityId, startAt, endAt, "Резервация по телефон");
        SecurityContextHolder.clearContext();

        Integer countAfterBlock = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM calendar_entry WHERE facility_id = ?",
                Integer.class,
                facilityId
        );
        assertEquals(1, countAfterBlock);

        authenticateAs(playerEmail, "PLAYER");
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

        authenticateAs(playerEmail, "PLAYER");
        try {
            var created = playerBookingService.createPendingBooking(facilityId, startAt, endAt);
            assertEquals("PENDING", created.getStatus());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void pendingBookingBlocksOverlappingRequestFromAnotherPlayer() {
        Instant startAt = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));

        authenticateAs(playerEmail, "PLAYER");
        CalendarEntry pending = playerBookingService.createPendingBooking(facilityId, startAt, endAt);
        assertEquals("PENDING", pending.getStatus());

        authenticateAs(player2Email, "PLAYER");
        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> playerBookingService.createPendingBooking(facilityId, startAt, endAt)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        SecurityContextHolder.clearContext();
    }

    @Test
    void pendingToConfirmedKeepsSlotBlocked() {
        Instant startAt = Instant.now().plus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));

        authenticateAs(playerEmail, "PLAYER");
        CalendarEntry pending = playerBookingService.createPendingBooking(facilityId, startAt, endAt);

        authenticateAs(ownerEmail, "OWNER");
        bookingDecisionService.decide(pending.getId(), BookingDecision.CONFIRMED);

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM calendar_entry WHERE id = ?",
                String.class,
                pending.getId()
        );
        assertEquals("CONFIRMED", status);

        authenticateAs(player2Email, "PLAYER");
        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> playerBookingService.createPendingBooking(facilityId, startAt, endAt)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        SecurityContextHolder.clearContext();
    }

    @Test
    void schedulerKeepsConfirmedBookingAfterExpiryAndStartTime() {
        UUID bookingId = UUID.randomUUID();
        Instant startAt = Instant.now().minus(Duration.ofHours(2));
        jdbcTemplate.update(
                """
                INSERT INTO calendar_entry (
                    id, facility_id, created_by, kind, start_at, end_at, status, expires_at
                ) VALUES (?, ?, ?, 'BOOKING', ?, ?, 'CONFIRMED', ?)
                """,
                bookingId, facilityId, playerId,
                Timestamp.from(startAt),
                Timestamp.from(startAt.plus(Duration.ofHours(1))),
                Timestamp.from(startAt.minus(Duration.ofMinutes(30)))
        );

        lifecycleScheduler.expireEntries();

        assertEquals("CONFIRMED", jdbcTemplate.queryForObject(
                "SELECT status FROM calendar_entry WHERE id = ?", String.class, bookingId));
    }

    @Test
    void pendingToRejectedReleasesSlotImmediately() {
        Instant startAt = Instant.now().plus(5, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));

        authenticateAs(playerEmail, "PLAYER");
        CalendarEntry pending = playerBookingService.createPendingBooking(facilityId, startAt, endAt);

        authenticateAs(ownerEmail, "OWNER");
        bookingDecisionService.decide(pending.getId(), BookingDecision.REJECTED);

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM calendar_entry WHERE id = ?",
                String.class,
                pending.getId()
        );
        assertEquals("REJECTED", status);

        authenticateAs(player2Email, "PLAYER");
        CalendarEntry newBooking = playerBookingService.createPendingBooking(facilityId, startAt, endAt);
        assertEquals("PENDING", newBooking.getStatus());
        SecurityContextHolder.clearContext();
    }

    @Test
    void externalBlockAppearsInPublicCalendar() {
        Instant startAt = Instant.now().plus(7, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));

        authenticateAs(ownerEmail, "OWNER");
        externalBlockService.create(facilityId, startAt, endAt, "Поддръжка / външна група");
        SecurityContextHolder.clearContext();

        FacilityCalendarResponse calendar = publicCalendarService.getPublicCalendar(
                facilityId,
                startAt.minus(Duration.ofHours(1)),
                endAt.plus(Duration.ofHours(1))
        );

        boolean foundBlock = calendar.busySlots().stream().anyMatch(slot ->
                "EXTERNAL_BLOCK".equalsIgnoreCase(slot.kind())
                        && !slot.startAt().isAfter(startAt)
                        && !slot.endAt().isBefore(endAt)
        );
        assertTrue(foundBlock);
    }

    @Test
    void expiredPendingBookingNoLongerBlocksCalendarOrNewBooking() {
        Instant startAt = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));
        Instant expiredAt = Instant.now().minus(Duration.ofMinutes(5));
        UUID bookingId = UUID.randomUUID();

        jdbcTemplate.update(
                """
                INSERT INTO calendar_entry (
                    id, facility_id, created_by, kind, start_at, end_at, status, expires_at
                ) VALUES (?, ?, ?, 'BOOKING', ?, ?, 'PENDING', ?)
                """,
                bookingId, facilityId, playerId,
                Timestamp.from(startAt),
                Timestamp.from(endAt),
                Timestamp.from(expiredAt)
        );

        lifecycleScheduler.expireEntries();
        assertEquals("EXPIRED", jdbcTemplate.queryForObject(
                "SELECT status FROM calendar_entry WHERE id = ?", String.class, bookingId));

        String bookingVersionQuery = "SELECT xmin::text FROM calendar_entry WHERE id = ?";
        String expiredBookingVersion = jdbcTemplate.queryForObject(bookingVersionQuery, String.class, bookingId);
        lifecycleScheduler.expireEntries();
        assertEquals(expiredBookingVersion, jdbcTemplate.queryForObject(bookingVersionQuery, String.class, bookingId));

        FacilityCalendarResponse calendar = publicCalendarService.getPublicCalendar(
                facilityId,
                startAt.minus(Duration.ofHours(1)),
                endAt.plus(Duration.ofHours(1))
        );
        boolean stillBlocking = calendar.busySlots().stream().anyMatch(slot ->
                "BOOKING".equalsIgnoreCase(slot.kind())
                        && "PENDING".equalsIgnoreCase(slot.status())
                        && !slot.startAt().isAfter(startAt)
                        && !slot.endAt().isBefore(endAt)
        );
        assertFalse(stillBlocking);

        authenticateAs(player2Email, "PLAYER");
        try {
            CalendarEntry newBooking = playerBookingService.createPendingBooking(facilityId, startAt, endAt);
            assertEquals("PENDING", newBooking.getStatus());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void finishedCommunityEventsAreDeactivatedWithoutAffectingCalendarEntries() {
        UUID sportId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        Instant pastStart = Instant.now().minus(Duration.ofHours(3));
        Instant pastEnd = Instant.now().minus(Duration.ofHours(2));

        jdbcTemplate.update(
                """
                INSERT INTO sport (id, code, name, weight_temp, weight_wind, weight_precipitation)
                VALUES (?, ?, ?, 0.500, 0.300, 0.200)
                """,
                sportId, "TEST_SP_" + sportId.toString().substring(0, 8), "Test Sport"
        );

        jdbcTemplate.update(
                """
                INSERT INTO community_event (
                    id, facility_id, sport_id, organizer_id, title, start_at, end_at,
                    invite_token_hash, expires_at, status, active
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, 'ACTIVE', true)
                """,
                eventId,
                facilityId,
                sportId,
                playerId,
                "Finished Match",
                Timestamp.from(pastStart),
                Timestamp.from(pastEnd),
                "hash-" + eventId
        );

        Integer calendarCountBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM calendar_entry WHERE facility_id = ?",
                Integer.class,
                facilityId
        );

        lifecycleScheduler.expireEntries();

        Boolean activeAfter = jdbcTemplate.queryForObject(
                "SELECT active FROM community_event WHERE id = ?",
                Boolean.class,
                eventId
        );
        assertEquals(Boolean.FALSE, activeAfter);

        String statusAfter = jdbcTemplate.queryForObject(
                "SELECT status FROM community_event WHERE id = ?",
                String.class,
                eventId
        );
        assertEquals("EXPIRED", statusAfter);

        String eventVersionQuery = "SELECT xmin::text FROM community_event WHERE id = ?";
        String expiredEventVersion = jdbcTemplate.queryForObject(eventVersionQuery, String.class, eventId);
        lifecycleScheduler.expireEntries();
        assertEquals(expiredEventVersion, jdbcTemplate.queryForObject(eventVersionQuery, String.class, eventId));

        Integer calendarCountAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM calendar_entry WHERE facility_id = ?",
                Integer.class,
                facilityId
        );
        assertEquals(calendarCountBefore, calendarCountAfter);

        jdbcTemplate.update("DELETE FROM community_event WHERE id = ?", eventId);
        jdbcTemplate.update("DELETE FROM sport WHERE id = ?", sportId);
    }

    @Test
    void fiveDayPublicCalendarLoadsWithin500Milliseconds() {
        Instant from = Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant to = from.plus(Duration.ofDays(5));

        for (int day = 0; day < 5; day++) {
            for (int hour = 0; hour < 4; hour++) {
                Instant slotStart = from.plus(Duration.ofDays(day)).plus(Duration.ofHours(hour * 3L));
                Instant slotEnd = slotStart.plus(Duration.ofHours(1));
                String kind = (day + hour) % 2 == 0 ? "BOOKING" : "EXTERNAL_BLOCK";
                String status = "BOOKING".equals(kind) ? "CONFIRMED" : "ACTIVE";
                UUID createdBy = "BOOKING".equals(kind) ? playerId : ownerId;

                jdbcTemplate.update(
                        """
                        INSERT INTO calendar_entry (
                            id, facility_id, created_by, kind, start_at, end_at, status, expires_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, NULL)
                        """,
                        UUID.randomUUID(),
                        facilityId,
                        createdBy,
                        kind,
                        Timestamp.from(slotStart),
                        Timestamp.from(slotEnd),
                        status
                );
            }
        }

        publicCalendarService.getPublicCalendar(facilityId, from, to);

        long startNs = System.nanoTime();
        FacilityCalendarResponse response = publicCalendarService.getPublicCalendar(facilityId, from, to);
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(response.busySlots().size() >= 20);
        assertTrue(
                elapsedMs < 500L,
                "5-day calendar took " + elapsedMs + " ms, expected < 500 ms"
        );
    }
}
