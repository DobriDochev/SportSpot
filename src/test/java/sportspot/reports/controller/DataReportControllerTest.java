package sportspot.reports.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import sportspot.common.exception.GlobalExceptionHandler;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;
import sportspot.reports.dto.CreateDataReportRequest;
import sportspot.reports.dto.DataReportDetailDto;
import sportspot.reports.dto.DataReportSummaryDto;
import sportspot.reports.dto.ReviewDataReportRequest;
import sportspot.reports.entity.ReportStatus;
import sportspot.reports.entity.ReportTargetField;
import sportspot.reports.service.DataReportService;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DataReportController.class)
@Import({GlobalExceptionHandler.class, DataReportControllerTest.TestSecurityConfig.class})
public class DataReportControllerTest {

    @TestConfiguration
    @EnableMethodSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain testFilterChain(HttpSecurity http) throws Exception {
            http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
            return http.build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DataReportService dataReportService;

    @MockBean
    private AppUserRepository appUserRepository;

    @Test
    @WithMockUser(username = "player@sportspot.bg", roles = "PLAYER")
    public void createReport_asPlayer_returns201() throws Exception {
        UUID playerId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();

        AppUser player = AppUser.builder()
                .id(playerId)
                .email("player@sportspot.bg")
                .displayName("Иван Играча")
                .role(Role.PLAYER)
                .build();

        when(appUserRepository.findByEmail("player@sportspot.bg")).thenReturn(Optional.of(player));

        DataReportDetailDto detail = new DataReportDetailDto(
                reportId,
                facilityId,
                "Южен парк — Открито баскетболно игрище",
                "PUBLIC",
                "ACTIVE",
                "07:00-22:00",
                Map.of(),
                playerId,
                "Иван Играча",
                "MAINTENANCE_ISSUE",
                "Счупено табло",
                ReportTargetField.MAINTENANCE_STATUS,
                "UNDER_MAINTENANCE",
                ReportStatus.OPEN,
                null,
                null,
                null,
                null,
                Instant.now()
        );

        when(dataReportService.createReport(eq(facilityId), eq(playerId), any(CreateDataReportRequest.class)))
                .thenReturn(detail);

        CreateDataReportRequest request = new CreateDataReportRequest(
                "MAINTENANCE_ISSUE",
                "Счупено табло",
                ReportTargetField.MAINTENANCE_STATUS,
                "UNDER_MAINTENANCE"
        );

        mockMvc.perform(post("/api/v1/facilities/{id}/reports", facilityId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(reportId.toString()))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    @WithMockUser(username = "player@sportspot.bg", roles = "PLAYER")
    void getAllReports_asPlayer_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reports"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "owner@sportspot.bg", roles = "OWNER")
    void reviewReport_asOwner_returns403() throws Exception {
        ReviewDataReportRequest request = new ReviewDataReportRequest(
                ReviewDataReportRequest.ReviewDecision.APPROVED,
                null,
                null,
                null
        );

        mockMvc.perform(patch("/api/v1/admin/reports/{id}", UUID.randomUUID())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @WithMockUser(username = "player@sportspot.bg", roles = "PLAYER")
    @CsvSource(delimiter = '|', textBlock = """
            category | {"category":" ","description":"Valid description"}
            description | {"category":"MAINTENANCE_ISSUE","description":"  "}
            proposedValueValid | {"category":"MAINTENANCE_ISSUE","description":"Valid description","targetField":"MAINTENANCE_STATUS"}
            proposedValueValid | {"category":"MAINTENANCE_ISSUE","description":"Valid description","proposedValue":"ACTIVE"}
            """)
    void invalidReportFieldsAreRejectedBeforeProcessing(String field, String payload) throws Exception {
        mockMvc.perform(post("/api/v1/facilities/{id}/reports", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details." + field).isString());
        verifyNoInteractions(dataReportService);
    }

    @Test
    @WithMockUser(username = "player@sportspot.bg", roles = "PLAYER")
    void reportTextRejectsControlCharactersAndOversizedFields() throws Exception {
        var payload = Map.of("category", "a".repeat(51), "description", "Some text" + (char) 0);
        mockMvc.perform(post("/api/v1/facilities/{id}/reports", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.category").isString())
                .andExpect(jsonPath("$.details.description").isString());
        verifyNoInteractions(dataReportService);
    }

    @Test
    @WithMockUser(username = "admin@sportspot.bg", roles = "ADMIN")
    public void getAllReports_asAdmin_returns200() throws Exception {
        DataReportSummaryDto summary = new DataReportSummaryDto(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Южен парк — Открито баскетболно игрище",
                "PUBLIC",
                "Иван Играча",
                "MAINTENANCE_ISSUE",
                "Счупено табло",
                ReportTargetField.MAINTENANCE_STATUS,
                "UNDER_MAINTENANCE",
                ReportStatus.OPEN,
                Instant.now()
        );

        when(dataReportService.getAllReports(ReportStatus.OPEN, "admin@sportspot.bg")).thenReturn(List.of(summary));

        mockMvc.perform(get("/api/v1/admin/reports").param("status", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("OPEN"));
    }

    @Test
    @WithMockUser(username = "admin@sportspot.bg", roles = "ADMIN")
    public void reviewReport_whenRejectedWithoutReason_returns400ValidationError() throws Exception {
        ReviewDataReportRequest invalidRequest = new ReviewDataReportRequest(
                ReviewDataReportRequest.ReviewDecision.REJECTED,
                "   ",
                null,
                null
        );

        mockMvc.perform(patch("/api/v1/admin/reports/{id}", UUID.randomUUID())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.rejectionReasonValid").isString());
    }
}
