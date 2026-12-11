package sportspot.identity.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import sportspot.admin.OwnerAdministrationController;
import sportspot.admin.OwnerAdministrationService;
import sportspot.booking.BookingDecision;
import sportspot.booking.BookingDecisionController;
import sportspot.booking.BookingDecisionService;
import sportspot.booking.CalendarEntry;
import sportspot.booking.CalendarEntryRepository;
import sportspot.booking.ExternalBlockController;
import sportspot.booking.ExternalBlockService;
import sportspot.catalog.controller.FacilityController;
import sportspot.catalog.controller.OwnerFacilityController;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.OwnerFacilityUpdate;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.mapper.FacilityMapper;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.catalog.service.FacilityService;
import sportspot.catalog.service.ManagedFacilityAccess;
import sportspot.catalog.service.OwnerFacilityService;
import sportspot.common.exception.BusinessRuleException;
import sportspot.identity.api.AuthController;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;
import sportspot.identity.service.AccountService;
import sportspot.identity.service.CurrentAccountAccess;
import sportspot.reports.controller.DataReportController;
import sportspot.reports.entity.DataReport;
import sportspot.reports.entity.ReportStatus;
import sportspot.reports.mapper.DataReportMapper;
import sportspot.reports.repository.DataReportRepository;
import sportspot.reports.service.DataReportService;
import sportspot.weather.api.WeatherController;
import sportspot.weather.model.WeatherData;
import sportspot.weather.service.WeatherService;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, FacilityController.class, WeatherController.class,
        OwnerAdministrationController.class, OwnerFacilityController.class, BookingDecisionController.class,
        ExternalBlockController.class, DataReportController.class})
@Import({SecurityConfig.class, TokenConfiguration.class, AccessTokens.class, AccountService.class,
        CurrentAccountAccess.class, OwnerAdministrationService.class, OwnerFacilityService.class, FacilityMapper.class,
        BookingDecisionService.class, ManagedFacilityAccess.class, ExternalBlockService.class,
        DataReportService.class, DataReportMapper.class,
        SecurityConfigTest.PlannedEndpoints.class})
class SecurityConfigTest {
    private static final String EMAIL = "player@example.test";
    private static final String PASSWORD = "TestPassword123!";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder passwords;
    @Autowired private AccessTokens tokens;
    @Autowired private JwtEncoder encoder;
    @Autowired private OwnerFacilityService ownerFacilities;
    @Autowired private BookingDecisionService bookingDecisions;
    @Autowired private ExternalBlockService externalBlocks;
    @Autowired private OwnerAdministrationService ownerAdministration;
    @Autowired private AccountService accountService;
    @Autowired private DataReportService dataReports;
    @MockBean private AppUserRepository users;
    @MockBean private FacilityService facilities;
    @MockBean private FacilityRepository facilityRepository;
    @MockBean private CalendarEntryRepository calendarEntries;
    @MockBean private DataReportRepository reports;
    @MockBean private WeatherService weather;
    private AppUser player;

    @BeforeEach
    void setUpAccount() {
        player = AppUser.builder()
                .id(UUID.randomUUID())
                .email(EMAIL)
                .passwordHash(passwords.encode(PASSWORD))
                .displayName("Test player")
                .role(Role.PLAYER)
                .build();
        when(users.findByCanonicalEmail(EMAIL)).thenReturn(Optional.of(player));
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(player));
        when(weather.getWeatherData("Sofia")).thenReturn(new WeatherData(22, 5, false));
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/facilities/42/calendar",
            "GET, /api/v1/invites/invitation",
            "POST, /api/v1/search",
            "GET, /actuator/health"
    })
    void publicRoutesAllowAnonymousRequests(String method, String path) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path)).andExpect(status().isOk());
    }

    @Test
    void facilityListAllowsAnonymousRequests() throws Exception {
        when(facilities.getFacilities(any())).thenReturn(List.of());
        mvc.perform(get("/api/v1/facilities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void facilityDetailAllowsAnonymousRequests() throws Exception {
        UUID id = UUID.randomUUID();
        when(facilities.getFacilityById(id)).thenReturn(new FacilityDetailDto(
                id, "Test facility", "Sofia", 42.68, 23.32, false, "PUBLIC",
                null, null, "ACTIVE", true, null, List.of()));
        mvc.perform(get("/api/v1/facilities/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void registrationReachesControllerWithoutToken() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid request fields"));
    }

    @Test
    void loginIssuesUsableTokenAndDoesNotCreateSession() throws Exception {
        var result = mvc.perform(post("/api/v1/auth/login").contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"player@example.test","password":"TestPassword123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.role").value("PLAYER"))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();
        String accessToken = json.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();

        mvc.perform(get("/api/weather/Sofia").header(AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/weather/Sofia")).andExpect(status().isUnauthorized());
    }

    @Test
    void inactiveAccountCannotObtainToken() throws Exception {
        player.setActive(false);
        mvc.perform(post("/api/v1/auth/login").contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"player@example.test","password":"TestPassword123!"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = EMAIL, roles = "PLAYER")
    void serviceMethodsRejectPlayerWithoutHttpFilter() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> ownerFacilities.update(id,
                new OwnerFacilityUpdate(null, null, null, "09:00-17:00", null)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> bookingDecisions.decide(id, BookingDecision.CONFIRMED))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> externalBlocks.remove(id, UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> dataReports.getAllReports(null, EMAIL))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(facilityRepository, calendarEntries, reports);
    }

    @Test
    @WithMockUser(username = EMAIL, roles = "ADMIN")
    void administrationServicesRejectInactiveAdminWithoutHttpFilter() {
        player.setRole(Role.ADMIN);
        player.setActive(false);
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> ownerAdministration.activateOwner(id))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> ownerAdministration.assignFacility(id, UUID.randomUUID()))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> accountService.createOwner("new@example.test", PASSWORD, "New owner"))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(facilityRepository);
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/admin/reports",
            "GET, /api/v1/admin/reports/{id}",
            "PATCH, /api/v1/admin/reports/{id}"
    })
    void administrativeReportOperationsRequireCurrentActiveAdmin(String method, String path) throws Exception {
        UUID reportId = UUID.randomUUID();
        path = path.replace("{id}", reportId.toString());
        var httpMethod = HttpMethod.valueOf(method);
        mvc.perform(reportRequest(httpMethod, path)).andExpect(status().isUnauthorized());
        mvc.perform(reportRequest(httpMethod, path).header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isForbidden());
        player.setRole(Role.OWNER);
        mvc.perform(reportRequest(httpMethod, path).header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isForbidden());

        player.setRole(Role.ADMIN);
        String adminToken = "Bearer " + tokens.issue(player);
        player.setActive(false);
        mvc.perform(reportRequest(httpMethod, path).header(AUTHORIZATION, adminToken))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));
        player.setActive(true);
        player.setRole(Role.OWNER);
        mvc.perform(reportRequest(httpMethod, path).header(AUTHORIZATION, adminToken))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_ROLE"));
        verifyNoInteractions(reports);

        player.setRole(Role.ADMIN);
        var report = DataReport.builder().id(reportId).status(ReportStatus.OPEN)
                .facility(Facility.builder().id(UUID.randomUUID()).name("Public facility").managementType("PUBLIC").build())
                .reporter(AppUser.builder().id(UUID.randomUUID()).displayName("Reporter").role(Role.PLAYER).build())
                .build();
        when(reports.findAllWithDetailsByStatus(null)).thenReturn(List.of(report));
        when(reports.findByIdWithDetails(reportId)).thenReturn(Optional.of(report));
        when(reports.save(report)).thenReturn(report);
        var response = mvc.perform(reportRequest(httpMethod, path).header(AUTHORIZATION, adminToken))
                .andExpect(status().isOk());
        if (HttpMethod.PATCH.equals(httpMethod)) {
            response.andExpect(jsonPath("$.status").value("APPROVED"));
            assertThat(report.getReviewedBy()).isSameAs(player);
        }
    }

    private MockHttpServletRequestBuilder reportRequest(HttpMethod method, String path) {
        var requestBuilder = request(method, path);
        if (HttpMethod.PATCH.equals(method)) {
            requestBuilder.contentType(APPLICATION_JSON).content("""
                    {"decision":"APPROVED"}
                    """);
        }
        return requestBuilder;
    }

    @ParameterizedTest
    @CsvSource({"CONFIRMED", "REJECTED"})
    void onlyAssignedOwnerCanDecidePendingBooking(BookingDecision decision) throws Exception {
        UUID bookingId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        var booking = mock(CalendarEntry.class);
        when(booking.getFacilityId()).thenReturn(facilityId);
        when(booking.getStatus()).thenReturn("PENDING");
        when(booking.getExpiresAt()).thenReturn(Instant.now().plusSeconds(120));
        when(calendarEntries.findBookingForUpdate(bookingId)).thenReturn(Optional.of(booking));
        Facility facility = Facility.builder().id(facilityId).managementType("MANAGED").build();
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(facility));
        String path = "/api/v1/owner/bookings/{id}";
        String payload = json.writeValueAsString(java.util.Map.of("decision", decision));

        mvc.perform(patch(path, bookingId).contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(path, bookingId).header(AUTHORIZATION, "Bearer " + tokens.issue(player))
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());
        mvc.perform(patch(path, bookingId).header(AUTHORIZATION, adminAuthorization())
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());

        player.setRole(Role.OWNER);
        facility.setOwner(AppUser.builder().id(UUID.randomUUID()).role(Role.OWNER).build());
        String ownerToken = "Bearer " + tokens.issue(player);
        mvc.perform(patch(path, bookingId).header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FACILITY_NOT_OWNED"));
        facility.setOwner(player);
        player.setActive(false);
        mvc.perform(patch(path, bookingId).header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());
        verify(booking, never()).decide(any());

        player.setActive(true);
        mvc.perform(patch(path, bookingId).header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(decision.name()));
        verify(booking).decide(decision);
    }

    @Test
    void ownerCannotDecideExpiredOrAlreadyDecidedBooking() throws Exception {
        UUID bookingId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        player.setRole(Role.OWNER);
        var booking = mock(CalendarEntry.class);
        when(booking.getFacilityId()).thenReturn(facilityId);
        when(booking.getStatus()).thenReturn("PENDING");
        when(booking.getExpiresAt()).thenReturn(Instant.now().minusSeconds(1));
        when(calendarEntries.findBookingForUpdate(bookingId)).thenReturn(Optional.of(booking));
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(
                Facility.builder().id(facilityId).managementType("MANAGED").owner(player).build()));
        var request = patch("/api/v1/owner/bookings/{id}", bookingId)
                .header(AUTHORIZATION, "Bearer " + tokens.issue(player))
                .contentType(APPLICATION_JSON).content("""
                        {"decision":"REJECTED"}
                        """);
        mvc.perform(request).andExpect(status().isConflict());
        when(booking.getStatus()).thenReturn("CONFIRMED");
        when(booking.getExpiresAt()).thenReturn(Instant.now().plusSeconds(120));
        mvc.perform(request).andExpect(status().isConflict());
        verify(booking, never()).decide(any());
    }

    @Test
    void onlyAssignedActiveOwnerCanCreateAndRemoveExternalBlock() throws Exception {
        UUID facilityId = UUID.randomUUID();
        UUID blockId = UUID.randomUUID();
        String path = "/api/v1/owner/facilities/{facilityId}/blocks";
        String payload = """
                {"startAt":"2027-01-15T10:00:00+02:00","endAt":"2027-01-15T11:00:00+02:00"}
                """;
        var create = post(path, facilityId).contentType(APPLICATION_JSON).content(payload);
        var remove = delete(path + "/{blockId}", facilityId, blockId);

        mvc.perform(create).andExpect(status().isUnauthorized());
        mvc.perform(remove).andExpect(status().isUnauthorized());
        for (String token : List.of("Bearer " + tokens.issue(player), adminAuthorization())) {
            mvc.perform(create.header(AUTHORIZATION, token)).andExpect(status().isForbidden());
            mvc.perform(remove.header(AUTHORIZATION, token)).andExpect(status().isForbidden());
            create = post(path, facilityId).contentType(APPLICATION_JSON).content(payload);
            remove = delete(path + "/{blockId}", facilityId, blockId);
        }

        player.setRole(Role.OWNER);
        String ownerToken = "Bearer " + tokens.issue(player);
        Facility facility = Facility.builder().id(facilityId).managementType("MANAGED")
                .owner(AppUser.builder().id(UUID.randomUUID()).role(Role.OWNER).build())
                .build();
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(facility));
        create.header(AUTHORIZATION, ownerToken);
        remove.header(AUTHORIZATION, ownerToken);

        mvc.perform(create).andExpect(status().isForbidden());
        mvc.perform(remove).andExpect(status().isForbidden());
        facility.setOwner(player);
        player.setActive(false);
        mvc.perform(create).andExpect(status().isForbidden());
        mvc.perform(remove).andExpect(status().isForbidden());
        verify(calendarEntries, never()).saveAndFlush(any(CalendarEntry.class));
        verify(calendarEntries, never()).deleteActiveExternalBlock(facilityId, blockId);

        player.setActive(true);
        var saved = mock(CalendarEntry.class);
        when(saved.getId()).thenReturn(blockId);
        when(saved.getFacilityId()).thenReturn(facilityId);
        when(saved.getStatus()).thenReturn("ACTIVE");
        when(calendarEntries.saveAndFlush(any(CalendarEntry.class))).thenAnswer(invocation -> {
            CalendarEntry block = invocation.getArgument(0);
            assertThat(block.getFacilityId()).isEqualTo(facilityId);
            assertThat(block.getCreatedBy()).isEqualTo(player.getId());
            assertThat(block.getKind()).isEqualTo("EXTERNAL_BLOCK");
            assertThat(block.getStatus()).isEqualTo("ACTIVE");
            assertThat(block.getStartAt()).isEqualTo(Instant.parse("2027-01-15T08:00:00Z"));
            assertThat(block.getEndAt()).isEqualTo(Instant.parse("2027-01-15T09:00:00Z"));
            return saved;
        });
        mvc.perform(create).andExpect(status().isCreated()).andExpect(jsonPath("$.blockId").value(blockId.toString()));

        when(calendarEntries.deleteActiveExternalBlock(facilityId, blockId)).thenReturn(1, 0);
        mvc.perform(remove).andExpect(status().isNoContent());
        mvc.perform(remove).andExpect(status().isNotFound());
    }

    @Test
    void externalBlockRequiresIncreasingInterval() throws Exception {
        UUID facilityId = UUID.randomUUID();
        player.setRole(Role.OWNER);
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(
                Facility.builder().id(facilityId).managementType("MANAGED").owner(player).build()));
        mvc.perform(post("/api/v1/owner/facilities/{id}/blocks", facilityId)
                        .header(AUTHORIZATION, "Bearer " + tokens.issue(player))
                        .contentType(APPLICATION_JSON).content("""
                                {"startAt":"2027-01-15T10:00:00Z","endAt":"2027-01-15T09:00:00Z"}
                                """))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_BLOCK_INTERVAL"));
        verify(calendarEntries, never()).saveAndFlush(any(CalendarEntry.class));
    }

    @Test
    void overlapConstraintReturnsConflictForExternalBlock() throws Exception {
        UUID facilityId = UUID.randomUUID();
        player.setRole(Role.OWNER);
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(
                Facility.builder().id(facilityId).managementType("MANAGED").owner(player).build()));
        var violation = new ConstraintViolationException("Calendar overlap",
                new SQLException("conflicting calendar interval", "23P01"), "excl_calendar_no_overlap");
        when(calendarEntries.saveAndFlush(any(CalendarEntry.class)))
                .thenThrow(new DataIntegrityViolationException("Calendar overlap", violation));
        mvc.perform(post("/api/v1/owner/facilities/{id}/blocks", facilityId)
                        .header(AUTHORIZATION, "Bearer " + tokens.issue(player))
                        .contentType(APPLICATION_JSON).content("""
                                {"startAt":"2027-01-15T10:00:00Z","endAt":"2027-01-15T11:00:00Z"}
                                """))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CALENDAR_OVERLAP"));
    }

    @Test
    void onlyAdminCanCreateOwnerAndPasswordIsHashed() throws Exception {
        String path = "/api/v1/admin/owners";
        String payload = """
                {"email":"Owner@example.test","password":"OwnerPassword123!","displayName":"Test owner"}
                """;
        mvc.perform(post(path).contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header(AUTHORIZATION, "Bearer " + tokens.issue(player))
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());

        when(users.saveAndFlush(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser saved = invocation.getArgument(0);
            assertThat(passwords.matches("OwnerPassword123!", saved.getPasswordHash())).isTrue();
            assertThat(saved.isActive()).isTrue();
            saved.setId(UUID.randomUUID());
            return saved;
        });
        mvc.perform(post(path).header(AUTHORIZATION, adminAuthorization())
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("owner@example.test"))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void adminCanActivateExistingAccountAndAssignManagedFacility() throws Exception {
        player.setActive(false);
        when(users.findById(player.getId())).thenReturn(Optional.of(player));
        UUID facilityId = UUID.randomUUID();
        Facility facility = Facility.builder().id(facilityId).managementType("MANAGED").build();
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(facility));
        String admin = adminAuthorization();
        String assignment = json.writeValueAsString(java.util.Map.of("ownerId", player.getId()));

        mvc.perform(put("/api/v1/admin/facilities/{id}/owner", facilityId).header(AUTHORIZATION, admin)
                        .contentType(APPLICATION_JSON).content(assignment))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/v1/admin/owners/{id}/activation", player.getId()).header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("OWNER"));
        assertThat(player.isActive()).isTrue();
        mvc.perform(put("/api/v1/admin/facilities/{id}/owner", facilityId).header(AUTHORIZATION, admin)
                        .contentType(APPLICATION_JSON).content(assignment))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ownerId").value(player.getId().toString()));
        assertThat(facility.getOwner()).isSameAs(player);
    }

    @Test
    void adminCannotAssignPublicFacilityOrConvertAnAdminAccount() throws Exception {
        UUID facilityId = UUID.randomUUID();
        Facility facility = Facility.builder().id(facilityId).managementType("PUBLIC").build();
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(facility));
        player.setRole(Role.ADMIN);
        when(users.findById(player.getId())).thenReturn(Optional.of(player));
        String admin = adminAuthorization();

        mvc.perform(put("/api/v1/admin/owners/{id}/activation", player.getId()).header(AUTHORIZATION, admin))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/v1/admin/facilities/{id}/owner", facilityId).header(AUTHORIZATION, admin)
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("ownerId", player.getId()))))
                .andExpect(status().isConflict());
        assertThat(player.getRole()).isEqualTo(Role.ADMIN);
        assertThat(facility.getOwner()).isNull();
    }

    private String adminAuthorization() {
        AppUser admin = AppUser.builder().id(UUID.randomUUID()).email("admin@example.test").role(Role.ADMIN).build();
        when(users.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        return "Bearer " + tokens.issue(admin);
    }

    @ParameterizedTest
    @CsvSource({
            "/api/v1/admin/owners/{id}/activation",
            "/api/v1/admin/facilities/{id}/owner"
    })
    void directAdministrativeRequestsCannotClaimAdminRole(String path) throws Exception {
        UUID id = UUID.randomUUID();
        String payload = json.writeValueAsString(java.util.Map.of("ownerId", player.getId(), "role", "ADMIN"));

        mvc.perform(directAdministrativeRequest(path, id, payload)).andExpect(status().isUnauthorized());
        String invalidToken = signedToken("untrusted-issuer", Instant.now().plusSeconds(120));
        mvc.perform(directAdministrativeRequest(path, id, payload).header(AUTHORIZATION, "Bearer " + invalidToken))
                .andExpect(status().isUnauthorized());
        for (Role role : List.of(Role.PLAYER, Role.OWNER)) {
            player.setRole(role);
            mvc.perform(directAdministrativeRequest(path, id, payload)
                            .header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(users, facilityRepository);
    }

    private MockHttpServletRequestBuilder directAdministrativeRequest(String path, UUID id, String payload) {
        return put(path, id).header("X-Role", "ADMIN").contentType(APPLICATION_JSON).content(payload);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            PATCH | /api/v1/owner/facilities/{facilityId} | {"openingHours":"10:00-20:00"}
            PATCH | /api/v1/owner/bookings/{bookingId} | {"decision":"CONFIRMED"}
            PATCH | /api/v1/owner/bookings/{bookingId} | {"decision":"REJECTED"}
            POST  | /api/v1/owner/facilities/{facilityId}/blocks | {"startAt":"2027-01-15T10:00:00Z","endAt":"2027-01-15T11:00:00Z"}
            DELETE | /api/v1/owner/facilities/{facilityId}/blocks/{blockId} |
            """)
    void refusedOwnerOperationsDoNotModifyFacilityOrCalendar(String method, String path, String payload)
            throws Exception {
        UUID facilityId = UUID.randomUUID();
        UUID bookingId = UUID.randomUUID();
        UUID blockId = UUID.randomUUID();
        String uri = path.replace("{facilityId}", facilityId.toString())
                .replace("{bookingId}", bookingId.toString())
                .replace("{blockId}", blockId.toString());
        HttpMethod httpMethod = HttpMethod.valueOf(method);
        mvc.perform(ownerRequest(httpMethod, uri, payload)).andExpect(status().isUnauthorized());
        mvc.perform(ownerRequest(httpMethod, uri, payload).header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(users, facilityRepository, calendarEntries);

        player.setRole(Role.OWNER);
        AppUser assignedOwner = AppUser.builder().id(UUID.randomUUID()).role(Role.OWNER).build();
        var facility = Facility.builder().id(facilityId).managementType("MANAGED").owner(assignedOwner)
                .openingHours("08:00-18:00").build();
        var booking = mock(CalendarEntry.class);
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(facility));
        when(booking.getFacilityId()).thenReturn(facilityId);
        when(calendarEntries.findBookingForUpdate(bookingId)).thenReturn(Optional.of(booking));
        mvc.perform(ownerRequest(httpMethod, uri, payload).header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FACILITY_NOT_OWNED"));

        assertThat(facility.getOpeningHours()).isEqualTo("08:00-18:00");
        assertThat(facility.getOwner()).isSameAs(assignedOwner);
        verify(booking, never()).decide(any());
        verify(calendarEntries, never()).saveAndFlush(any(CalendarEntry.class));
        verify(calendarEntries, never()).deleteActiveExternalBlock(any(), any());
    }

    private MockHttpServletRequestBuilder ownerRequest(HttpMethod method, String uri, String payload) {
        var builder = request(method, uri);
        if (payload != null) {
            builder.contentType(APPLICATION_JSON).content(payload);
        }
        return builder;
    }

    @Test
    void onlyAssignedActiveOwnerCanEditFacility() throws Exception {
        UUID id = UUID.randomUUID();
        Facility facility = Facility.builder().id(id).name("Test facility").managementType("MANAGED").build();
        when(facilityRepository.findByIdForUpdate(id)).thenReturn(Optional.of(facility));
        String path = "/api/v1/owner/facilities/{id}";
        String payload = """
                {"openingHours":"09:00-17:00"}
                """;
        mvc.perform(patch(path, id).header(AUTHORIZATION, "Bearer " + tokens.issue(player))
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());
        mvc.perform(patch(path, id).header(AUTHORIZATION, adminAuthorization())
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());

        player.setRole(Role.OWNER);
        facility.setOwner(AppUser.builder().id(UUID.randomUUID()).role(Role.OWNER).build());
        String ownerToken = "Bearer " + tokens.issue(player);
        mvc.perform(patch(path, id).header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FACILITY_NOT_OWNED"));
        assertThat(facility.getOpeningHours()).isNull();

        facility.setOwner(player);
        player.setActive(false);
        mvc.perform(patch(path, id).header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());
        assertThat(facility.getOpeningHours()).isNull();

        player.setActive(true);
        mvc.perform(patch(path, id).header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"managementType":"PUBLIC"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(path, id).header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openingHours").value("09:00-17:00"));
        assertThat(facility.getOpeningHours()).isEqualTo("09:00-17:00");
        assertThat(facility.getManagementType()).isEqualTo("MANAGED");
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/weather/Sofia",
            "GET, /api/v1/facilities/42/private",
            "GET, /api/v1/invites/invitation/private",
            "POST, /api/v1/facilities/42/bookings",
            "POST, /api/v1/facilities/42/reports",
            "POST, /api/v1/events",
            "PATCH, /api/v1/owner/facilities/42",
            "PATCH, /api/v1/admin/reports/42"
    })
    void protectedRoutesChallengeAnonymousRequests(String method, String path) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(WWW_AUTHENTICATE, startsWith("Bearer")));
    }

    @Test
    void rejectsMalformedExpiredAndWrongIssuerTokens() throws Exception {
        assertInvalidToken("invalid");
        assertInvalidToken(signedToken("sportspot", Instant.now().minusSeconds(120)));
        assertInvalidToken(signedToken("another-issuer", Instant.now().plusSeconds(120)));
    }

    @Test
    void allowsPreflightFromConfiguredFrontend() throws Exception {
        mvc.perform(options("/api/v1/events")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void rejectsPreflightFromUnconfiguredOrigin() throws Exception {
        mvc.perform(options("/api/v1/events")
                        .header("Origin", "https://unconfigured.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @ParameterizedTest
    @CsvSource({
            "POST, /api/v1/events, PLAYER, OWNER",
            "POST, /api/v1/facilities/42/bookings, PLAYER, ADMIN"
    })
    void protectedOperationsEnforceRoles(String method, String path, Role allowed, Role denied) throws Exception {
        player.setRole(allowed);
        mvc.perform(request(HttpMethod.valueOf(method), path).header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isOk());
        player.setRole(denied);
        mvc.perform(request(HttpMethod.valueOf(method), path).header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isForbidden());
    }

    private void assertInvalidToken(String token) throws Exception {
        mvc.perform(get("/api/weather/Sofia").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(WWW_AUTHENTICATE, startsWith("Bearer error=\"invalid_token\"")));
    }

    private String signedToken(String issuer, Instant expiresAt) {
        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(EMAIL)
                .expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @RestController
    static class PlannedEndpoints {
        @GetMapping({"/actuator/health", "/api/v1/facilities/{id}/calendar",
                "/api/v1/facilities/{id}/private", "/api/v1/invites/{token}", "/api/v1/invites/{token}/private"})
        String read() {
            return "OK";
        }

        @PostMapping({"/api/v1/search", "/api/v1/events", "/api/v1/facilities/{id}/bookings"})
        String create() {
            return "OK";
        }

    }
}
