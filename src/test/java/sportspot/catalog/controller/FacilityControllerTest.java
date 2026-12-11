package sportspot.catalog.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.dto.SportSummaryDto;
import sportspot.common.exception.GlobalExceptionHandler;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.catalog.service.FacilityService;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class FacilityControllerTest {

    @Mock
    private FacilityService facilityService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        FacilityController controller = new FacilityController(facilityService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getFacilities_returnsOkWithList() throws Exception {
        UUID id = UUID.randomUUID();
        FacilitySummaryDto dto = new FacilitySummaryDto(
                id,
                "Зала Триадица — Закрито баскетболно игрище",
                "ул. Хан Аспарух, Триадица",
                42.6879,
                23.3176,
                true,
                "PUBLIC",
                "ACTIVE",
                List.of(new SportSummaryDto(UUID.randomUUID(), "BASKETBALL", "Basketball"))
        );

        when(facilityService.getFacilities(any())).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/facilities").param("indoor", "true"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].indoor").value(true));
    }

    @Test
    void getFacilityById_whenNotFound_returns404WithStandardErrorBody() throws Exception {
        UUID missingId = UUID.randomUUID();
        when(facilityService.getFacilityById(missingId))
                .thenThrow(new ResourceNotFoundException("FACILITY_NOT_FOUND", "Обектът не е намерен"));

        mockMvc.perform(get("/api/v1/facilities/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("FACILITY_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Обектът не е намерен"));
    }

    @Test
    void getFacilityById_withInvalidUuid_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/facilities/{id}", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details.parameter").value("id"));
    }

    @Test
    void getFacilitiesWithInvalidFilterTypeReturnsInvalidParameter() throws Exception {
        mockMvc.perform(get("/api/v1/facilities").param("indoor", "not-a-boolean"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details.indoor").isString());
    }
}
