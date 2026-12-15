package sportspot.catalog.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublicCatalogIntegrationTest {
    private static final String CATALOG = "/api/v1/facilities";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID indoorFacility;
    private UUID outdoorFacility;
    private UUID inactiveFacility;
    private String sportCode;
    private String sportName;

    @BeforeEach
    void insertCatalogFixtures() {
        UUID sportId = UUID.randomUUID();
        sportCode = "CATALOG_" + sportId;
        sportName = "Catalog sport " + sportId;
        jdbc.update("""
                INSERT INTO sport (id, code, name, weight_temp, weight_wind, weight_precipitation)
                VALUES (?, ?, ?, 0.500, 0.300, 0.200)
                """, sportId, sportCode, sportName);

        indoorFacility = insertFacility(true, true);
        outdoorFacility = insertFacility(false, true);
        inactiveFacility = insertFacility(true, false);
        insertFacility(true, true);
        for (UUID facilityId : new UUID[]{indoorFacility, outdoorFacility, inactiveFacility}) {
            jdbc.update("INSERT INTO facility_sport (facility_id, sport_id) VALUES (?, ?)", facilityId, sportId);
        }
    }

    @Test
    void anonymousVisitorCanBrowseActiveFacilitiesAndViewDetails() throws Exception {
        mvc.perform(get(CATALOG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItems(indoorFacility.toString(), outdoorFacility.toString())))
                .andExpect(jsonPath("$[*].id", not(hasItem(inactiveFacility.toString()))));

        mvc.perform(get(CATALOG + "/{id}", indoorFacility))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(indoorFacility.toString()))
                .andExpect(jsonPath("$.sports[0].code").value(sportCode));

        mvc.perform(get(CATALOG + "/{id}", inactiveFacility))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FACILITY_NOT_FOUND"));
    }

    @Test
    void anonymousVisitorCanSearchBySportCodeOrNameAndIndoorType() throws Exception {
        mvc.perform(get(CATALOG).param("sport", " " + sportCode.toLowerCase(Locale.ROOT) + " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", hasItems(indoorFacility.toString(), outdoorFacility.toString())));

        mvc.perform(get(CATALOG).param("sport", sportName.toUpperCase(Locale.ROOT)).param("indoor", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(indoorFacility.toString()));

        mvc.perform(get(CATALOG).param("sport", "UNKNOWN_" + UUID.randomUUID()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    private UUID insertFacility(boolean indoor, boolean active) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO facility (id, name, latitude, longitude, indoor, management_type, active)
                VALUES (?, ?, 42.6977, 23.3219, ?, 'PUBLIC', ?)
                """, id, "Catalog facility " + id, indoor, active);
        return id;
    }
}
