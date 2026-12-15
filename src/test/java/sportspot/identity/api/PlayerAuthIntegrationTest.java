package sportspot.identity.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlayerAuthIntegrationTest {
    private static final String PASSWORD = "TestPassword123!";
    private static final String DISPLAY_NAME = "Test Player";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    private final String email = "player-" + UUID.randomUUID() + "@example.test";

    @AfterEach
    void removeTestAccount() {
        jdbc.update("DELETE FROM app_user WHERE email = ?", email);
    }

    @Test
    void registeredPlayerCanLogInWithTheSameAccount() throws Exception {
        var registration = register(email.toUpperCase(Locale.ROOT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").value(DISPLAY_NAME))
                .andExpect(jsonPath("$.role").value("PLAYER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        var account = users.findByEmail(email).orElseThrow();
        assertThat(account.getRole()).isEqualTo(Role.PLAYER);
        assertThat(account.isActive()).isTrue();
        assertThat(account.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, account.getPasswordHash())).isTrue();
        assertThat(json.readTree(registration.getResponse().getContentAsString()).path("id").asText())
                .isEqualTo(account.getId().toString());

        var login = login(email.toUpperCase(Locale.ROOT), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.id").value(account.getId().toString()))
                .andExpect(jsonPath("$.account.role").value("PLAYER"))
                .andExpect(jsonPath("$.account.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();
        String token = json.readTree(login.getResponse().getContentAsString()).path("accessToken").asText();
        assertThat(token).isNotBlank();

        mvc.perform(get("/api/v1/owner/bookings/pending"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/owner/bookings/pending").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void registrationRejectsTheSameEmailWithDifferentCase() throws Exception {
        register(email).andExpect(status().isCreated());

        register(email.toUpperCase(Locale.ROOT))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void loginWithWrongPasswordDoesNotIssueAToken() throws Exception {
        register(email).andExpect(status().isCreated());

        login(email, "WrongPassword123!")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    private ResultActions register(String registrationEmail) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "email", registrationEmail, "password", PASSWORD, "displayName", DISPLAY_NAME))));
    }

    private ResultActions login(String loginEmail, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", loginEmail, "password", password))));
    }
}
