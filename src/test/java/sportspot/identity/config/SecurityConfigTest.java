package sportspot.identity.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import sportspot.catalog.controller.FacilityController;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.service.FacilityService;
import sportspot.identity.api.AuthController;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;
import sportspot.identity.service.AccountService;
import sportspot.weather.api.WeatherController;
import sportspot.weather.model.WeatherData;
import sportspot.weather.service.WeatherService;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, FacilityController.class, WeatherController.class})
@Import({SecurityConfig.class, TokenConfiguration.class, AccessTokens.class, AccountService.class,
        SecurityConfigTest.PlannedEndpoints.class})
class SecurityConfigTest {
    private static final String EMAIL = "player@example.test";
    private static final String PASSWORD = "TestPassword123!";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder passwords;
    @Autowired private AccessTokens tokens;
    @Autowired private JwtEncoder encoder;
    @MockBean private AppUserRepository users;
    @MockBean private FacilityService facilities;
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
            "POST, /api/v1/facilities/42/bookings, PLAYER, ADMIN",
            "POST, /api/v1/facilities/42/reports, PLAYER, OWNER",
            "PATCH, /api/v1/owner/facilities/42, OWNER, ADMIN",
            "PATCH, /api/v1/admin/reports/42, ADMIN, PLAYER"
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

        @PostMapping({"/api/v1/search", "/api/v1/events", "/api/v1/facilities/{id}/bookings",
                "/api/v1/facilities/{id}/reports"})
        String create() {
            return "OK";
        }

        @PatchMapping({"/api/v1/owner/facilities/{id}", "/api/v1/admin/reports/{id}"})
        String update() {
            return "OK";
        }
    }
}
