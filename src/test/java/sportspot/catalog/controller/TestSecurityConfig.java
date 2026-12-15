package sportspot.catalog.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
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
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.UpdateFacilityProfileRequest;
import sportspot.catalog.service.FacilityService;
import sportspot.common.exception.GlobalExceptionHandler;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OwnerFacilityController.class)
@Import({GlobalExceptionHandler.class, OwnerFacilityControllerTest.TestSecurityConfig.class})
class OwnerFacilityControllerTest {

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
    private FacilityService facilityService;

    @MockBean
    private AppUserRepository appUserRepository;

    @Test
    @WithMockUser(username = "owner@sportspot.bg", roles = "OWNER")
    void updateProfile_asOwnerWithValidData_returns200() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();

        AppUser owner = AppUser.builder()
                .id(ownerId)
                .email("owner@sportspot.bg")
                .displayName("Собственик")
                .role(Role.OWNER)
                .build();

        when(appUserRepository.findByEmail("owner@sportspot.bg")).thenReturn(Optional.of(owner));

        FacilityDetailDto responseDto = new FacilityDetailDto(
                facilityId,
                "Спортен център Лозенец",
                "ул. Богатица 12",
                42.6812,
                23.3245,
                true,
                "MANAGED",
                "Тартан",
                "MONDAY: 08:00-22:00",
                "ACTIVE",
                true,
                "Собственик",
                List.of()
        );

        when(facilityService.updateFacilityProfile(eq(facilityId), eq(ownerId), any(UpdateFacilityProfileRequest.class)))
                .thenReturn(responseDto);

        UpdateFacilityProfileRequest request = new UpdateFacilityProfileRequest(
                "Обновено описание",
                "Тартан",
                Map.of(DayOfWeek.MONDAY, "08:00-22:00"),
                "ACTIVE"
        );

        mockMvc.perform(put("/api/v1/owner/facilities/{id}/profile", facilityId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.surface").value("Тартан"));
    }

    @Test
    @WithMockUser(username = "owner@sportspot.bg", roles = "OWNER")
    void updateProfile_whenInvalidTimeInterval_returns400() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();

        AppUser owner = AppUser.builder()
                .id(ownerId)
                .email("owner@sportspot.bg")
                .displayName("Собственик")
                .role(Role.OWNER)
                .build();

        when(appUserRepository.findByEmail("owner@sportspot.bg")).thenReturn(Optional.of(owner));

        UpdateFacilityProfileRequest invalidRequest = new UpdateFacilityProfileRequest(
                "Описание",
                "Тартан",
                Map.of(DayOfWeek.MONDAY, "22:00-08:00"),
                "ACTIVE"
        );

        mockMvc.perform(put("/api/v1/owner/facilities/{id}/profile", facilityId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @WithMockUser(username = "player@sportspot.bg", roles = "PLAYER")
    void getMyFacilities_asPlayer_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/owner/facilities"))
                .andExpect(status().isForbidden());
    }
}