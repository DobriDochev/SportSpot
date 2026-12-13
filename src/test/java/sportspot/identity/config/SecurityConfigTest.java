package sportspot.identity.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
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
import sportspot.common.exception.ApiErrorController;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.identity.api.AuthController;
import sportspot.identity.api.LoginRequest;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
        ApiErrorController.class, SecurityConfigTest.PlannedEndpoints.class, SecurityConfigTest.ProxyValidatedEndpoint.class})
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
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.details.email").isString());
    }

    @Test
    void requestParameterViolationsUseTheCommonValidationResponse() throws Exception {
        mvc.perform(get("/api/v1/facilities/42/calendar").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.limit").isString());
    }

    @Test
    void missingAndEmptyRequiredParametersHaveDistinctCodes() throws Exception {
        String path = "/api/validation-test/required";
        String token = "Bearer " + tokens.issue(player);
        mvc.perform(get(path).header(AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("MISSING_PARAMETER"))
                .andExpect(jsonPath("$.details.parameter").value("limit"));

        mvc.perform(get(path).param("limit", "").header(AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details.parameter").value("limit"));
    }

    @Test
    void unknownApiRouteReturnsSafeNotFoundResponse() throws Exception {
        String path = "/api/v1/nonexistent-private-resource";
        mvc.perform(get(path).header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(content().string(not(containsString(path))));
    }

    @Test
    void unsupportedHttpMethodReturnsCommonErrorAndAllowedMethods() throws Exception {
        mvc.perform(put("/api/v1/facilities").header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").isString());
    }

    @Test
    void unsupportedResponseFormatReturnsCommonError() throws Exception {
        when(facilities.getFacilities(any())).thenReturn(List.of());
        mvc.perform(get("/api/v1/facilities").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(406))
                .andExpect(jsonPath("$.code").value("NOT_ACCEPTABLE"))
                .andExpect(jsonPath("$.message").isString());
    }

    @Test
    void unsupportedRequestMediaTypeReturnsCommonError() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.TEXT_PLAIN).content("plain text"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"))
                .andExpect(jsonPath("$.message").isString());
        verifyNoInteractions(users);
    }

    @Test
    void temporaryServiceFailureReturnsCommonErrorWithoutInternalReason() throws Exception {
        when(facilities.getFacilities(any())).thenThrow(
                new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "internal service URL"));
        mvc.perform(get("/api/v1/facilities"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(content().string(not(containsString("internal service URL"))));
    }

   @Test
    void proxyValidatedParametersUseTheCommonValidationResponse() throws Exception {
        mvc.perform(get("/api/validation-test/proxy").param("value", "private-value")
                        .header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(content().string(not(containsString("private-value"))));
    
    }

    @Test
    void returnValueViolationRemainsASafeServerError() throws Exception {
        mvc.perform(get("/api/validation-test/return-value").header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void malformedJsonOmitsParserDetailsAndRequestContent() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"password\":internal-secret}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(content().string(not(containsString("internal-secret"))));
    }

    @Test
    void unexpectedErrorReturnsSafeCommonBody() throws Exception {
        when(facilities.getFacilities(any())).thenThrow(new IllegalStateException("internal database address"));
        mvc.perform(get("/api/v1/facilities"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(content().string(not(containsString("internal database address"))))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void domainErrorDoesNotExposeRawExceptionMessage() throws Exception {
        UUID id = UUID.randomUUID();
        when(facilities.getFacilityById(id)).thenThrow(new ResourceNotFoundException(
                "FACILITY_NOT_FOUND", "SELECT password_hash FROM app_user WHERE access_token = 'private-token'"));
        mvc.perform(get("/api/v1/facilities/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FACILITY_NOT_FOUND"))
                .andExpect(content().string(not(containsString("password_hash"))))
                .andExpect(content().string(not(containsString("private-token"))));
    }

    @Test
    void errorDispatchIgnoresClientFlagsAndTechnicalAttributes() throws Exception {
        mvc.perform(get("/error").param("trace", "true").param("message", "true").param("errors", "true")
                        .with(request -> {
                            request.setDispatcherType(DispatcherType.ERROR);
                            request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 500);
                            request.setAttribute(RequestDispatcher.ERROR_MESSAGE, "internal SQL statement");
                            request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, new IllegalStateException("private token"));
                            return request;
                        }))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("internal SQL statement"))))
                .andExpect(content().string(not(containsString("private token"))));
    }

    @Test
    void interpolatedValidationMessageDoesNotEchoTheSubmittedSecret() throws Exception {
        mvc.perform(post("/api/validation-test/sensitive")
                        .header(AUTHORIZATION, "Bearer " + tokens.issue(player))
                        .contentType(APPLICATION_JSON).content("""
                                {"value":"submitted-secret"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.value").isString())
                .andExpect(content().string(not(containsString("submitted-secret"))));
    }

    @Test
    void accountEntityAndCredentialRequestsHidePasswordDataWhenSerialized() throws Exception {
        assertThat(json.writeValueAsString(player)).doesNotContain("passwordHash", player.getPasswordHash());
        var credentials = new LoginRequest(EMAIL, PASSWORD);
        assertThat(json.writeValueAsString(credentials)).doesNotContain("password", PASSWORD);
    }

    @Test
    void duplicateEmailKeepsDomainConflictCode() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(APPLICATION_JSON).content("""
                        {"email":"player@example.test","password":"TestPassword123!","displayName":"Test player"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void databaseConflictsOmitInternalDetails() throws Exception {
        when(facilities.getFacilities(any())).thenThrow(
                new DataIntegrityViolationException("database failure",
                        new SQLException("private_index_name", "23505")),
                new OptimisticLockingFailureException("private_row_version"));
        mvc.perform(get("/api/v1/facilities"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(content().string(not(containsString("private_index_name"))));
        mvc.perform(get("/api/v1/facilities"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"))
                .andExpect(content().string(not(containsString("private_row_version"))));
    }

    @Test
    void unexpectedIntegrityViolationStaysASafeServerError() throws Exception {
        when(facilities.getFacilities(any())).thenThrow(new DataIntegrityViolationException("database failure",
                new SQLException("private_not_null_column", "23502")));
        mvc.perform(get("/api/v1/facilities"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(content().string(not(containsString("private_not_null_column"))));
    }

    @Test
    void serviceAccessDenialDistinguishesAnonymousAndAuthenticatedRequests() throws Exception {
        when(facilities.getFacilities(any())).thenThrow(new AccessDeniedException("internal permission rule"));
        mvc.perform(get("/api/v1/facilities"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/v1/facilities").header(AUTHORIZATION, "Bearer " + tokens.issue(player)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(content().string(not(containsString("internal permission rule"))));
    }

    @Test
    void loginIssuesUsableTokenAndDoesNotCreateSession() throws Exception {
        var result = mvc.perform(post("/api/v1/auth/login").contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"player@example.test","password":"TestPassword123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.role").value("PLAYER"))
                .andExpect(jsonPath("$.account.password").doesNotExist())
                .andExpect(jsonPath("$.account.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString(PASSWORD))))
                .andExpect(content().string(not(containsString(player.getPasswordHash()))))
                .andExpect(header().string("Cache-Control", "no-store"))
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
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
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
        Instant now = Instant.now();
        var booking = mock(CalendarEntry.class);
        when(booking.getFacilityId()).thenReturn(facilityId);
        when(booking.getStatus()).thenReturn("PENDING");
        when(booking.getExpiresAt()).thenReturn(now.plusSeconds(120));
        when(booking.getStartAt()).thenReturn(now.plusSeconds(3600));
        when(booking.getEndAt()).thenReturn(now.plusSeconds(7200));
        when(calendarEntries.findBookingForUpdate(bookingId)).thenReturn(Optional.of(booking));
        Facility facility = Facility.builder().id(facilityId).managementType("MANAGED").build();
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(facility));
        String path = "/api/v1/owner/bookings/{id}";
        String payload = json.writeValueAsString(Map.of("decision", decision));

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

        doAnswer(invocation -> {
            BookingDecision arg = invocation.getArgument(0);
            when(booking.getStatus()).thenReturn(arg.name());
            return null;
        }).when(booking).decide(any());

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
        when(booking.getExpiresAt()).thenReturn(Instant.now().minusSeconds(10));
        when(calendarEntries.findBookingForUpdate(bookingId)).thenReturn(Optional.of(booking));
        Facility facility = Facility.builder().id(facilityId).managementType("MANAGED").owner(player).build();
        when(facilityRepository.findByIdForUpdate(facilityId)).thenReturn(Optional.of(facility));
        String ownerToken = "Bearer " + tokens.issue(player);

        mvc.perform(patch("/api/v1/owner/bookings/{id}", bookingId)
                        .header(AUTHORIZATION, ownerToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"decision":"CONFIRMED"}
                                """))
                .andExpect(status().isConflict());
        verify(booking, never()).decide(any());
    }

    private String adminAuthorization() {
        AppUser admin = AppUser.builder()
                .id(UUID.randomUUID())
                .email("admin@example.test")
                .passwordHash(passwords.encode(PASSWORD))
                .displayName("Admin")
                .role(Role.ADMIN)
                .active(true)
                .build();
        when(users.findByCanonicalEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(users.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        return "Bearer " + tokens.issue(admin);
    }

    @RestController
    @Validated
    static class PlannedEndpoints {
        @GetMapping("/api/v1/facilities/42/calendar")
        String calendar(@RequestParam(required = false) @Min(1) Integer limit) {
            return "ok";
        }

        @GetMapping("/api/v1/invites/invitation")
        String invite() {
            return "ok";
        }

        @PostMapping("/api/v1/search")
        String search() {
            return "ok";
        }

        @GetMapping("/actuator/health")
        String health() {
            return "ok";
        }

        @GetMapping("/api/validation-test/required")
        String required(@RequestParam Integer limit) {
            return "ok";
        }

        @GetMapping("/api/validation-test/return-value")
        @NotBlank
        String returnValue() {
            return "";
        }

        @PostMapping("/api/validation-test/sensitive")
        String sensitive(@Valid @RequestBody SensitivePayload payload) {
            return "ok";
        }

        record SensitivePayload(@NotBlank @Size(max = 5) String value) {
        }
    }

    @RestController
    @Validated
    static class ProxyValidatedEndpoint {
        @GetMapping("/api/validation-test/proxy")
        String proxy(@RequestParam("value") @Size(min = 10) String value) {
            return value;
        }
    }
}
