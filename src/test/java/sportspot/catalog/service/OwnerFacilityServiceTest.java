package sportspot.catalog.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import sportspot.catalog.dto.FacilityDetailDto;
import sportspot.catalog.dto.FacilitySummaryDto;
import sportspot.catalog.dto.UpdateFacilityProfileRequest;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.OpeningHours;
import sportspot.catalog.mapper.FacilityMapper;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OwnerFacilityServiceTest {

    @Mock
    private FacilityRepository facilityRepository;

    private FacilityService facilityService;

    private AppUser owner;
    private AppUser otherOwner;
    private Facility ownedFacility;

    @BeforeEach
    void setUp() {
        FacilityMapper mapper = new FacilityMapper();
        facilityService = new FacilityService(facilityRepository, mapper);

        owner = AppUser.builder()
                .id(UUID.randomUUID())
                .email("owner1@sportspot.bg")
                .displayName("Собственик 1")
                .role(Role.OWNER)
                .active(true)
                .build();

        otherOwner = AppUser.builder()
                .id(UUID.randomUUID())
                .email("owner2@sportspot.bg")
                .displayName("Собственик 2")
                .role(Role.OWNER)
                .active(true)
                .build();

        ownedFacility = Facility.builder()
                .id(UUID.randomUUID())
                .name("Спортен център Лозенец")
                .owner(owner)
                .surface("Акрил")
                .openingHoursByDay(OpeningHours.parse("MONDAY: 08:00-22:00"))
                .maintenanceStatus("ACTIVE")
                .active(true)
                .build();
    }

    @Test
    void getOwnedFacilities_returnsOnlyFacilitiesForOwner() {
        when(facilityRepository.findAllByOwnerId(owner.getId())).thenReturn(List.of(ownedFacility));

        List<FacilitySummaryDto> result = facilityService.getOwnedFacilities(owner.getId());

        assertEquals(1, result.size());
        assertEquals(ownedFacility.getId(), result.get(0).id());
        verify(facilityRepository).findAllByOwnerId(owner.getId());
    }

    @Test
    void updateFacilityProfile_whenOwnerMatches_updatesFieldsAndReturnsDetail() {
        UpdateFacilityProfileRequest request = new UpdateFacilityProfileRequest(
                "Обновено описание на игрището",
                "Изкуствена трева",
                Map.of(
                        DayOfWeek.MONDAY, "09:00-21:00",
                        DayOfWeek.SUNDAY, "CLOSED"
                ),
                "UNDER_MAINTENANCE"
        );

        when(facilityRepository.findByIdWithOwnerAndSports(ownedFacility.getId()))
                .thenReturn(Optional.of(ownedFacility));
        when(facilityRepository.save(any(Facility.class))).thenAnswer(inv -> inv.getArgument(0));

        FacilityDetailDto updated = facilityService.updateFacilityProfile(
                ownedFacility.getId(),
                owner.getId(),
                request
        );

        assertEquals("Изкуствена трева", ownedFacility.getSurface());
        assertEquals("UNDER_MAINTENANCE", ownedFacility.getMaintenanceStatus());
        assertTrue(ownedFacility.getOpeningHours().contains("MONDAY: 09:00-21:00"));
        assertTrue(ownedFacility.getOpeningHours().contains("SUNDAY: CLOSED"));
        assertEquals("UNDER_MAINTENANCE", updated.maintenanceStatus());
        verify(facilityRepository).save(ownedFacility);
    }

    @Test
    void updateFacilityProfile_whenDifferentOwner_throwsForbidden403() {
        UpdateFacilityProfileRequest request = new UpdateFacilityProfileRequest(
                "Чужда редакция",
                "Тартан",
                Map.of(DayOfWeek.MONDAY, "08:00-20:00"),
                "ACTIVE"
        );

        when(facilityRepository.findByIdWithOwnerAndSports(ownedFacility.getId()))
                .thenReturn(Optional.of(ownedFacility));

        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> facilityService.updateFacilityProfile(ownedFacility.getId(), otherOwner.getId(), request)
        );

        assertEquals("FORBIDDEN_FACILITY_ACCESS", ex.getCode());
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(facilityRepository, never()).save(any());
    }

    @Test
    void getOwnedFacilityById_whenDifferentOwner_throwsForbidden403() {
        when(facilityRepository.findByIdWithOwnerAndSports(ownedFacility.getId()))
                .thenReturn(Optional.of(ownedFacility));

        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> facilityService.getOwnedFacilityById(ownedFacility.getId(), otherOwner.getId())
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }
}