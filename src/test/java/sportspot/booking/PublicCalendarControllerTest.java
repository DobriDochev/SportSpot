package sportspot.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PublicCalendarController.class)
@AutoConfigureMockMvc(addFilters = false)
class PublicCalendarControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PublicCalendarService publicCalendarService;

    @Test
    void returns200AndCalendarResponseForValidRequest() throws Exception {
        UUID facilityId = UUID.randomUUID();
        Instant from = Instant.parse("2026-12-14T06:00:00Z");
        Instant to = Instant.parse("2026-12-14T10:00:00Z");

        FacilityCalendarResponse response = new FacilityCalendarResponse(
                facilityId,
                "Mon-Fri 08:00-12:00",
                from,
                to,
                List.of(),
                List.of(new FacilityCalendarResponse.FreeSlotDto(from, to, 240L))
        );

        when(publicCalendarService.getPublicCalendar(eq(facilityId), eq(from), eq(to)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/facilities/{facilityId}/calendar", facilityId)
                        .param("from", from.toString())
                        .param("to", to.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facilityId").value(facilityId.toString()))
                .andExpect(jsonPath("$.freeSlots.length()").value(1));
    }

    @Test
    void returns400WhenFacilityIdIsNotUuid() throws Exception {
        mockMvc.perform(get("/api/v1/facilities/{facilityId}/calendar", "not-a-uuid"))
                .andExpect(status().isBadRequest());
    }
}
