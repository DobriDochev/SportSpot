package sportspot.catalog.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.FacilityFilterRequest;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.OpeningHours;
import sportspot.catalog.entity.Sport;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.catalog.mapper.FacilityMapper;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FacilityServiceTest {

    @Mock
    private FacilityRepository facilityRepository;

    private FacilityService facilityService;
    private UUID facilityId;
    private Facility sampleFacility;

    @BeforeEach
    void setUp() {
        facilityService = new FacilityService(facilityRepository, new FacilityMapper());
        facilityId = UUID.randomUUID();

        Sport basketball = Sport.builder()
                .id(UUID.randomUUID())
                .code("BASKETBALL")
                .name("Basketball")
                .weightTemp(new BigDecimal("0.300"))
                .weightWind(new BigDecimal("0.300"))
                .weightPrecipitation(new BigDecimal("0.400"))
                .build();

        AppUser owner = AppUser.builder()
                .id(UUID.randomUUID())
                .email("owner@sportspot.bg")
                .displayName("Петър Собственик")
                .role(Role.OWNER)
                .active(true)
                .build();

        sampleFacility = Facility.builder()
                .id(facilityId)
                .name("Южен парк — Открито баскетболно игрище")
                .address("бул. Гоце Делчев, Южен парк")
                .latitude(42.6714)
                .longitude(23.3082)
                .indoor(false)
                .managementType("PUBLIC")
                .surface("Asphalt")
                .openingHoursByDay(OpeningHours.parse("07:00-22:00"))
                .maintenanceStatus("ACTIVE")
                .active(true)
                .owner(owner)
                .sports(Set.of(basketball))
                .build();
    }

    @Test
    void getFacilities_returnsFilteredList() {
        when(facilityRepository.findActiveFacilities("BASKETBALL", false))
                .thenReturn(List.of(sampleFacility));

        List<FacilitySummaryDto> result = facilityService.getFacilities(
                new FacilityFilterRequest("  BASKETBALL  ", false, null, null)
        );

        assertEquals(1, result.size());
        assertEquals("Южен парк — Открито баскетболно игрище", result.get(0).name());
        assertFalse(result.get(0).indoor());
        assertEquals("BASKETBALL", result.get(0).sports().get(0).code());
        verify(facilityRepository).findActiveFacilities("BASKETBALL", false);
    }

    @Test
    void getFacilityById_whenExists_returnsDetailDto() {
        when(facilityRepository.findActiveByIdWithDetails(facilityId))
                .thenReturn(Optional.of(sampleFacility));

        FacilityDetailDto detail = facilityService.getFacilityById(facilityId);

        assertEquals(facilityId, detail.id());
        assertEquals("Asphalt", detail.surface());
        assertEquals("07:00-22:00", detail.openingHours());
        assertEquals("Петър Собственик", detail.ownerDisplayName());
        assertTrue(detail.active());
    }

    @Test
    void getFacilityById_whenMissing_throwsResourceNotFoundException() {
        UUID missingId = UUID.randomUUID();
        when(facilityRepository.findActiveByIdWithDetails(missingId))
                .thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> facilityService.getFacilityById(missingId)
        );

        assertEquals("FACILITY_NOT_FOUND", ex.getCode());
    }
}
