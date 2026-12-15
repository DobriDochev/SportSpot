package sportspot.reports.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import sportspot.identity.config.AccessTokens;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminReportIntegrationTest {
    private static final String REPORTS = "/api/v1/admin/reports";
    private static final String REPORT = REPORTS + "/{id}";
    private static final String APPROVAL = """
            {"decision":"APPROVED"}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private AccessTokens tokens;

    private final UUID adminId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private final UUID facilityId = UUID.randomUUID();
    private final UUID reportId = UUID.randomUUID();

    @BeforeEach
    void insertFixtures() {
        insertAccount(adminId, Role.ADMIN);
        insertAccount(playerId, Role.PLAYER);
        jdbc.update("""
                INSERT INTO facility (id, name, latitude, longitude, indoor, management_type, opening_hours)
                VALUES (?, 'Reported facility', 42.6977, 23.3219, true, 'PUBLIC', '08:00-18:00')
                """, facilityId);
        jdbc.update("""
                INSERT INTO data_report (id, facility_id, reporter_id, category, description,
                                         target_field, proposed_value)
                VALUES (?, ?, ?, 'FACILITY_DATA', 'Opening hours have changed', 'OPENING_HOURS', '09:00-17:00')
                """, reportId, facilityId, playerId);
    }

    @AfterEach
    void removeFixtures() {
        jdbc.update("DELETE FROM data_report WHERE id = ?", reportId);
        jdbc.update("DELETE FROM facility WHERE id = ?", facilityId);
        jdbc.update("DELETE FROM app_user WHERE id IN (?, ?)", adminId, playerId);
    }

    @Test
    void adminCanReviewAndApproveAnOpenReport() throws Exception {
        String admin = bearerFor(adminId);
        mvc.perform(get(REPORTS).param("status", "OPEN").header(AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(reportId.toString())));
        mvc.perform(get(REPORT, reportId).header(AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.proposedValue").value("09:00-17:00"));

        mvc.perform(patch(REPORT, reportId).header(AUTHORIZATION, admin)
                        .contentType(APPLICATION_JSON).content(APPROVAL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedById").value(adminId.toString()))
                .andExpect(jsonPath("$.reviewedAt").isNotEmpty())
                .andExpect(jsonPath("$.currentOpeningHours").value("09:00-17:00"));

        mvc.perform(get(REPORTS).param("status", "OPEN").header(AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(reportId.toString()))));
        mvc.perform(get(REPORTS).param("status", "APPROVED").header(AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(reportId.toString())));
        assertEquals("09:00-17:00", jdbc.queryForObject(
                "SELECT opening_hours FROM facility WHERE id = ?", String.class, facilityId));

        mvc.perform(patch(REPORT, reportId).header(AUTHORIZATION, admin)
                        .contentType(APPLICATION_JSON).content(APPROVAL))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REPORT_ALREADY_REVIEWED"));
    }

    @Test
    void anonymousVisitorAndPlayerCannotAccessAdminReportOperations() throws Exception {
        String player = bearerFor(playerId);
        mvc.perform(get(REPORTS)).andExpect(status().isUnauthorized());
        mvc.perform(get(REPORTS).header(AUTHORIZATION, player))
                .andExpect(status().isForbidden());
        mvc.perform(get(REPORT, reportId).header(AUTHORIZATION, player))
                .andExpect(status().isForbidden());
        mvc.perform(patch(REPORT, reportId).header(AUTHORIZATION, player)
                        .contentType(APPLICATION_JSON).content(APPROVAL))
                .andExpect(status().isForbidden());
        assertEquals("OPEN", jdbc.queryForObject(
                "SELECT status FROM data_report WHERE id = ?", String.class, reportId));
    }

    private String bearerFor(UUID accountId) {
        return "Bearer " + tokens.issue(users.findById(accountId).orElseThrow());
    }

    private void insertAccount(UUID id, Role role) {
        jdbc.update("""
                INSERT INTO app_user (id, email, password_hash, display_name, role)
                VALUES (?, ?, 'unused', 'Report test user', ?)
                """, id, "report-test-" + id + "@example.test", role.name());
    }
}
