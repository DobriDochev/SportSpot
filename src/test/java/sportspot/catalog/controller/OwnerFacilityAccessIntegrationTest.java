package sportspot.catalog.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import sportspot.testing.IntegrationTest;
import org.springframework.test.web.servlet.MockMvc;
import sportspot.identity.config.AccessTokens;
import sportspot.identity.repository.AppUserRepository;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class OwnerFacilityAccessIntegrationTest {
    private static final String OWNER_FACILITY_PROFILE = "/api/v1/owner/facilities/{id}/profile";
    private static final String UPDATE = """
            {"surface":"Clay","openingHoursByDay":{"MONDAY":"09:00-17:00"},"maintenanceStatus":"ACTIVE"}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private AccessTokens tokens;

    private final UUID ownerId = UUID.randomUUID();
    private final UUID otherOwnerId = UUID.randomUUID();
    private final UUID assignedFacilityId = UUID.randomUUID();
    private final UUID otherFacilityId = UUID.randomUUID();

    @AfterEach
    void removeFixtures() {
        jdbc.update("DELETE FROM facility WHERE id IN (?, ?)", assignedFacilityId, otherFacilityId);
        jdbc.update("DELETE FROM app_user WHERE id IN (?, ?)", ownerId, otherOwnerId);
    }

    @Test
    void ownerCanUpdateOnlyTheFacilityAssignedToTheirAccount() throws Exception {
        insertOwner(ownerId);
        insertOwner(otherOwnerId);
        insertFacility(assignedFacilityId, ownerId);
        insertFacility(otherFacilityId, otherOwnerId);
        String bearer = "Bearer " + tokens.issue(users.findById(ownerId).orElseThrow());

        mvc.perform(put(OWNER_FACILITY_PROFILE, otherFacilityId).header(AUTHORIZATION, bearer)
                        .contentType(APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(put(OWNER_FACILITY_PROFILE, assignedFacilityId).header(AUTHORIZATION, bearer)
                        .contentType(APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assignedFacilityId.toString()))
                .andExpect(jsonPath("$.openingHours").value("MONDAY: 09:00-17:00"));

        String openingHoursQuery = """
                SELECT day_of_week || ' ' || opens_at || '-' || closes_at
                FROM facility_opening_hours WHERE facility_id = ?
                """;
        assertEquals("MONDAY 09:00:00-17:00:00",
                jdbc.queryForObject(openingHoursQuery, String.class, assignedFacilityId));
        assertEquals("FRIDAY 08:00:00-18:00:00",
                jdbc.queryForObject(openingHoursQuery, String.class, otherFacilityId));
    }

    private void insertOwner(UUID id) {
        jdbc.update("""
                INSERT INTO app_user (id, email, password_hash, display_name, role)
                VALUES (?, ?, 'unused', 'Test owner', 'OWNER')
                """, id, "owner-" + id + "@example.test");
    }

    private void insertFacility(UUID id, UUID assignedOwnerId) {
        jdbc.update("""
                INSERT INTO facility (id, name, latitude, longitude, indoor, management_type, owner_id)
                VALUES (?, 'Test facility', 42.6977, 23.3219, true, 'MANAGED', ?)
                """, id, assignedOwnerId);
        jdbc.update("""
                INSERT INTO facility_opening_hours (facility_id, day_of_week, closed, opens_at, closes_at)
                VALUES (?, 'FRIDAY', FALSE, '08:00', '18:00')
                """, id);
    }
}
