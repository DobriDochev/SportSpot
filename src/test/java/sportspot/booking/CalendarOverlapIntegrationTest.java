package sportspot.booking;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import sportspot.testing.IntegrationTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestClientException;
import sportspot.common.exception.BusinessRuleException;
import sportspot.config.LifecycleScheduler;
import sportspot.identity.config.AccessTokens;
import sportspot.identity.repository.AppUserRepository;
import sportspot.weather.service.WeatherService;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class CalendarOverlapIntegrationTest {

    @Autowired
    private WeatherService weatherService;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private AccessTokens tokens;

    @Autowired
    private AppUserRepository users;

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
        String request = """
                {"startAt":"%s","endAt":"%s"}
                """.formatted(startAt, endAt);
        List<String> players = List.of(bearerFor(playerId), bearerFor(player2Id));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<MvcResult> results;

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<MvcResult>> attempts = players.stream()
                    .map(bearer -> pool.submit(() -> {
                        ready.countDown();
                        assertTrue(start.await(5, TimeUnit.SECONDS));
                        return mvc.perform(post("/api/v1/facilities/{id}/bookings", facilityId)
                                        .header(AUTHORIZATION, bearer)
                                        .contentType(APPLICATION_JSON).content(request))
                                .andReturn();
                    }))
                    .toList();
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            results = List.of(attempts.getFirst().get(10, TimeUnit.SECONDS),
                    attempts.getLast().get(10, TimeUnit.SECONDS));
        }

        var responses = results.stream().map(MvcResult::getResponse).toList();
        assertEquals(List.of(201, 409), responses.stream().map(response -> response.getStatus()).sorted().toList());
        var conflict = responses.stream().filter(response -> response.getStatus() == 409).findFirst().orElseThrow();
        String code = json.readTree(conflict.getContentAsString()).path("code").asText();
        assertTrue(List.of("CALENDAR_OVERLAP", "CONCURRENT_MODIFICATION").contains(code),
                "Unexpected booking conflict code: " + code);
        assertEquals(List.of("PENDING"), jdbcTemplate.queryForList("""
                SELECT status FROM calendar_entry
                WHERE facility_id = ? AND kind = 'BOOKING' AND start_at = ? AND end_at = ?
                """, String.class, facilityId, Timestamp.from(startAt), Timestamp.from(endAt)));
    }

    private String bearerFor(UUID userId) {
        return "Bearer " + tokens.issue(users.findById(userId).orElseThrow());
    }

    @Test
    void weatherOutageDoesNotBlockCatalogBookingOrCommunityEvent() throws Exception {
        UUID publicFacilityId = UUID.randomUUID();
        UUID sportId = UUID.randomUUID();
        Instant startAt = Instant.now().plus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));
        String player = bearerFor(playerId);
        when(weatherService.getHourlyForecastWithFallback(
                42.6977,
                23.3219,
                startAt,
                endAt
        )).thenThrow(new RestClientException("Weather provider unavailable"));

        try {
            jdbcTemplate.update("""
                    INSERT INTO sport (id, code, name, weight_temp, weight_wind, weight_precipitation)
                    VALUES (?, ?, 'Mini Football', 0.500, 0.300, 0.200)
                    """, sportId, "WEATHER_" + sportId);
            jdbcTemplate.update("""
                    INSERT INTO facility (id, name, address, latitude, longitude, indoor, management_type)
                    VALUES (?, 'Outdoor test court', 'Sofia', 42.6977, 23.3219, false, 'PUBLIC')
                    """, publicFacilityId);

            mvc.perform(get("/api/v1/facilities"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(publicFacilityId.toString())));
            mvc.perform(get("/api/v1/facilities/{id}", publicFacilityId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(publicFacilityId.toString()));
            mvc.perform(post("/api/v1/facilities/{id}/bookings", facilityId)
                            .header(AUTHORIZATION, player).contentType(APPLICATION_JSON).content("""
                                    {"startAt":"%s","endAt":"%s"}
                                    """.formatted(startAt, endAt)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("PENDING"));
            var event = mvc.perform(post("/api/v1/events")
                            .header(AUTHORIZATION, player).contentType(APPLICATION_JSON).content("""
                                    {"facilityId":"%s","sportId":"%s","title":"Outdoor match",
                                     "startAt":"%s","endAt":"%s"}
                                    """.formatted(publicFacilityId, sportId, startAt, endAt)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.inviteToken").isNotEmpty())
                    .andReturn();
            verifyNoInteractions(weatherService);

            String inviteToken = json.readTree(event.getResponse().getContentAsString()).path("inviteToken").asText();
            mvc.perform(get("/api/v1/invites/{token}", inviteToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Outdoor match"))
                    .andExpect(jsonPath("$.weather.available").value(false));
            verify(weatherService).getHourlyForecastWithFallback(
                    42.6977,
                    23.3219,
                    startAt,
                    endAt
            );
        } finally {
            jdbcTemplate.update("DELETE FROM community_event WHERE facility_id = ?", publicFacilityId);
            jdbcTemplate.update("DELETE FROM facility WHERE id = ?", publicFacilityId);
            jdbcTemplate.update("DELETE FROM sport WHERE id = ?", sportId);
        }
    }

    @Test
    void externalBlockAppearsInCalendarAndPreventsOverlappingBooking() throws Exception {
        Instant startAt = Instant.now().plus(4, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));
        String request = """
                {"startAt":"%s","endAt":"%s"}
                """.formatted(startAt, endAt);
        String blockPath = "/api/v1/owner/facilities/{facilityId}/blocks";
        String owner = bearerFor(ownerId);
        mvc.perform(post(blockPath, facilityId).header(AUTHORIZATION, owner)
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.facilityId").value(facilityId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mvc.perform(get("/api/v1/facilities/{facilityId}/calendar", facilityId)
                        .param("from", startAt.toString()).param("to", endAt.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.busySlots[0].kind").value("EXTERNAL_BLOCK"))
                .andExpect(jsonPath("$.busySlots[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.freeSlots").isEmpty());

        mvc.perform(post(blockPath, facilityId).header(AUTHORIZATION, owner)
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CALENDAR_OVERLAP"));
        mvc.perform(post("/api/v1/facilities/{id}/bookings", facilityId)
                        .header(AUTHORIZATION, bearerFor(playerId))
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CALENDAR_OVERLAP"));

        assertEquals(List.of("EXTERNAL_BLOCK"), jdbcTemplate.queryForList(
                "SELECT kind FROM calendar_entry WHERE facility_id = ?", String.class, facilityId));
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
    @ParameterizedTest
@CsvSource({
        "30, 90",   // 19:30 - 20:30 (застъпва втората половина на 19:00 - 20:00)
        "-30, 30"   // 18:30 - 19:30 (застъпва първата половина на 19:00 - 20:00)
})
void pendingBookingBlocksPartiallyOverlappingIntervalFromAnotherPlayer(
        long overlapStartOffsetMinutes,
        long overlapEndOffsetMinutes
) {
    Instant slotStart = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
    Instant slotEnd = slotStart.plus(Duration.ofHours(1));

    authenticateAs(playerEmail, "PLAYER");
    try {
        CalendarEntry pending = playerBookingService.createPendingBooking(facilityId, slotStart, slotEnd);
        assertEquals("PENDING", pending.getStatus());

        Instant overlappingStart = slotStart.plus(Duration.ofMinutes(overlapStartOffsetMinutes));
        Instant overlappingEnd = slotStart.plus(Duration.ofMinutes(overlapEndOffsetMinutes));

        authenticateAs(player2Email, "PLAYER");
        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> playerBookingService.createPendingBooking(facilityId, overlappingStart, overlappingEnd)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    } finally {
        SecurityContextHolder.clearContext();
    }
}

    @ParameterizedTest
    @CsvSource({"CONFIRMED, 409, code, CALENDAR_OVERLAP", "REJECTED, 201, status, PENDING"})
    void ownerDecisionControlsWhetherAnotherPlayerCanBookTheSlot(
            String decision, int retryStatus, String retryField, String retryValue) throws Exception {
        Instant startAt = Instant.now().plus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        Instant endAt = startAt.plus(Duration.ofHours(1));
        String request = """
                {"startAt":"%s","endAt":"%s"}
                """.formatted(startAt, endAt);
        String bookings = "/api/v1/facilities/{id}/bookings";
        String pendingBookings = "/api/v1/owner/bookings/pending";
        String owner = bearerFor(ownerId);
        var created = mvc.perform(post(bookings, facilityId).header(AUTHORIZATION, bearerFor(playerId))
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andReturn();
        String bookingId = json.readTree(created.getResponse().getContentAsString()).path("bookingId").asText();
        mvc.perform(get(pendingBookings).header(AUTHORIZATION, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(bookingId)));

        mvc.perform(patch("/api/v1/owner/bookings/{id}", bookingId).header(AUTHORIZATION, owner)
                        .contentType(APPLICATION_JSON).content("""
                                {"decision":"%s"}
                                """.formatted(decision)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(bookingId))
                .andExpect(jsonPath("$.status").value(decision));
        assertEquals(decision, jdbcTemplate.queryForObject(
                "SELECT status FROM calendar_entry WHERE id = ?", String.class, UUID.fromString(bookingId)));
        mvc.perform(get(pendingBookings).header(AUTHORIZATION, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(bookingId))));
        mvc.perform(post(bookings, facilityId).header(AUTHORIZATION, bearerFor(player2Id))
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().is(retryStatus))
                .andExpect(jsonPath("$." + retryField).value(retryValue));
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
