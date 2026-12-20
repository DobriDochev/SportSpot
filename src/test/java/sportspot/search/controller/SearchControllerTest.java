package sportspot.search.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.GlobalExceptionHandler;
import sportspot.search.dto.SearchRequest;
import sportspot.search.dto.SearchResponse;
import sportspot.search.service.SearchService;
import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SearchControllerTest {

    @Mock
    private SearchService searchService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        mockMvc = MockMvcBuilders.standaloneSetup(new SearchController(searchService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void search_withIsoStartAtAndSportId_returnsOk() throws Exception {
        UUID sportId = UUID.randomUUID();
        Instant startAt = Instant.parse("2026-12-21T16:00:00Z");
        SearchResponse response = new SearchResponse(
                SportType.TABLE_TENNIS,
                startAt,
                startAt.plusSeconds(3600),
                42.6977,
                23.3219,
                SuitabilityStatus.GREEN,
                85.0,
                false,
                "Благоприятни метеорологични условия за игра на открито.",
                List.of(),
                List.of()
        );
        when(searchService.search(any())).thenReturn(response);

        String body = """
                {
                  "sportId": "%s",
                  "startAt": "2026-12-21T18:00:00+02:00",
                  "durationMinutes": 60,
                  "latitude": 42.6977,
                  "longitude": 23.3219
                }
                """.formatted(sportId);

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sport").value("TABLE_TENNIS"))
                .andExpect(jsonPath("$.overallWeatherStatus").value("GREEN"))
                .andExpect(jsonPath("$.lowestOutdoorScorePercent").value(85.0));

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(searchService).search(captor.capture());
        assertThat(captor.getValue().sportId()).isEqualTo(sportId);
        assertThat(captor.getValue().startAt()).isEqualTo(startAt);
        assertThat(captor.getValue().durationMinutes()).isEqualTo(60);
    }

    @Test
    void search_withDateStartTimeAndDistrict_returnsOk() throws Exception {
        Instant startAt = Instant.parse("2026-12-21T16:00:00Z");
        when(searchService.search(any())).thenReturn(new SearchResponse(
                SportType.MINI_FOOTBALL, startAt, startAt.plusSeconds(5400),
                42.6468, 23.3775, SuitabilityStatus.NEUTRAL, null, false, null, List.of(), List.of()
        ));

        String body = """
                {
                  "sport": "MINI_FOOTBALL",
                  "date": "2026-12-21",
                  "startTime": "18:00",
                  "durationMinutes": 90,
                  "district": "Младост"
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sport").value("MINI_FOOTBALL"));

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(searchService).search(captor.capture());
        assertThat(captor.getValue().date()).isEqualTo(LocalDate.of(2026, 12, 21));
        assertThat(captor.getValue().startTime()).isEqualTo(LocalTime.of(18, 0));
        assertThat(captor.getValue().district()).isEqualTo("Младост");
    }

    @Test
    void search_invalidDuration_returns400ValidationError() throws Exception {
        String body = """
                {
                  "sport": "BASKETBALL",
                  "date": "2026-12-21",
                  "startTime": "18:00",
                  "durationMinutes": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.durationMinutes").exists());

        verifyNoInteractions(searchService);
    }

    @Test
    void search_businessRuleViolation_returns400WithDomainCode() throws Exception {
        when(searchService.search(any())).thenThrow(new BusinessRuleException(
                "FORECAST_HORIZON_EXCEEDED",
                "Търсенето е допустимо само в рамките на 5-дневния прогнозен хоризонт",
                HttpStatus.BAD_REQUEST
        ));

        String body = """
                {
                  "sport": "BASKETBALL",
                  "date": "2026-12-30",
                  "startTime": "18:00",
                  "durationMinutes": 60
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FORECAST_HORIZON_EXCEEDED"));
    }
}