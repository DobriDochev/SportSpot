package sportspot.reports.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.OpeningHours;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;
import sportspot.reports.dto.CreateDataReportRequest;
import sportspot.reports.dto.DataReportDetailDto;
import sportspot.reports.dto.ReviewDataReportRequest;
import sportspot.reports.entity.DataReport;
import sportspot.reports.entity.ReportStatus;
import sportspot.reports.entity.ReportTargetField;
import sportspot.reports.mapper.DataReportMapper;
import sportspot.reports.repository.DataReportRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataReportServiceTest {

    @Mock
    private DataReportRepository dataReportRepository;

    @Mock
    private FacilityRepository facilityRepository;

    @Mock
    private AppUserRepository appUserRepository;

    private DataReportService dataReportService;

    private AppUser player;
    private AppUser owner;
    private AppUser admin;
    private Facility publicFacility;

    @BeforeEach
    void setUp() {
        DataReportMapper mapper = new DataReportMapper();
        dataReportService = new DataReportService(
                dataReportRepository,
                facilityRepository,
                appUserRepository,
                mapper
        );

        player = AppUser.builder()
                .id(UUID.randomUUID())
                .email("player@sportspot.bg")
                .displayName("Иван Играча")
                .role(Role.PLAYER)
                .active(true)
                .build();

        owner = AppUser.builder()
                .id(UUID.randomUUID())
                .email("owner@sportspot.bg")
                .displayName("Петър Собственик")
                .role(Role.OWNER)
                .active(true)
                .build();

        admin = AppUser.builder()
                .id(UUID.randomUUID())
                .email("admin@sportspot.bg")
                .displayName("Администратор SportSpot")
                .role(Role.ADMIN)
                .active(true)
                .build();

        publicFacility = Facility.builder()
                .id(UUID.randomUUID())
                .name("Южен парк — Открито баскетболно игрище")
                .managementType("PUBLIC")
                .maintenanceStatus("ACTIVE")
                .openingHoursByDay(OpeningHours.parse("07:00-22:00"))
                .active(true)
                .build();
    }

    @Test
    void createReport_whenPlayerAndPublicFacility_savesAndReturnsDetail() {
        CreateDataReportRequest request = new CreateDataReportRequest(
                "MAINTENANCE_ISSUE",
                "Единият кош е без ринг",
                ReportTargetField.MAINTENANCE_STATUS,
                "UNDER_MAINTENANCE"
        );

        when(appUserRepository.findById(player.getId())).thenReturn(Optional.of(player));
        when(facilityRepository.findActiveByIdWithDetails(publicFacility.getId()))
                .thenReturn(Optional.of(publicFacility));
        when(dataReportRepository.save(any(DataReport.class))).thenAnswer(invocation -> {
            DataReport r = invocation.getArgument(0);
            r.setId(UUID.randomUUID());
            r.setCreatedAt(Instant.now());
            return r;
        });

        DataReportDetailDto result = dataReportService.createReport(
                publicFacility.getId(),
                player.getId(),
                request
        );

        assertNotNull(result.id());
        assertEquals(ReportStatus.OPEN, result.status());
        assertEquals(ReportTargetField.MAINTENANCE_STATUS, result.targetField());
        assertEquals("UNDER_MAINTENANCE", result.proposedValue());
        assertEquals(player.getId(), result.reporterId());
        verify(dataReportRepository).save(any(DataReport.class));
    }

    @Test
    void createReport_whenFacilityIsManaged_savesReport() {
        Facility managedFacility = Facility.builder()
                .id(UUID.randomUUID())
                .name("Частна зала")
                .managementType("MANAGED")
                .active(true)
                .build();

        CreateDataReportRequest request = new CreateDataReportRequest(
                "INACCURATE_INFO",
                "Неточно работно време",
                null,
                null
        );

        when(appUserRepository.findById(player.getId())).thenReturn(Optional.of(player));
        when(facilityRepository.findActiveByIdWithDetails(managedFacility.getId()))
                .thenReturn(Optional.of(managedFacility));

        when(dataReportRepository.save(any(DataReport.class))).thenAnswer(inv -> inv.getArgument(0));

        DataReportDetailDto result =
                dataReportService.createReport(managedFacility.getId(), player.getId(), request);

        assertEquals(managedFacility.getId(), result.facilityId());
        assertEquals("MANAGED", result.facilityManagementType());
        assertEquals(ReportStatus.OPEN, result.status());
        verify(dataReportRepository).save(any(DataReport.class));
    }

    @Test
    void createReport_whenReporterIsNotPlayer_throwsForbidden() {
        CreateDataReportRequest request = new CreateDataReportRequest(
                "MAINTENANCE_ISSUE",
                "Проблем с настилката",
                null,
                null
        );

        when(appUserRepository.findById(owner.getId())).thenReturn(Optional.of(owner));

        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> dataReportService.createReport(publicFacility.getId(), owner.getId(), request)
        );

        assertEquals("FORBIDDEN_ROLE", ex.getCode());
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(dataReportRepository, never()).save(any());
    }

    @Test
    void reviewReport_whenApproved_appliesCorrectionToFacilityAndUpdatesStatus() {
        UUID reportId = UUID.randomUUID();
        DataReport openReport = DataReport.builder()
                .id(reportId)
                .facility(publicFacility)
                .reporter(player)
                .category("MAINTENANCE_ISSUE")
                .description("Площадката е в ремонт")
                .targetField(ReportTargetField.MAINTENANCE_STATUS)
                .proposedValue("UNDER_MAINTENANCE")
                .status(ReportStatus.OPEN)
                .createdAt(Instant.now())
                .build();

        ReviewDataReportRequest request = new ReviewDataReportRequest(
                ReviewDataReportRequest.ReviewDecision.APPROVED,
                null,
                null,
                null
        );

        when(appUserRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(dataReportRepository.findByIdWithDetails(reportId)).thenReturn(Optional.of(openReport));
        when(facilityRepository.save(any(Facility.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dataReportRepository.save(any(DataReport.class))).thenAnswer(inv -> inv.getArgument(0));

        DataReportDetailDto reviewed = dataReportService.reviewReport(reportId, admin.getEmail(), request);

        assertEquals(ReportStatus.APPROVED, reviewed.status());
        assertEquals("UNDER_MAINTENANCE", publicFacility.getMaintenanceStatus());
        assertEquals("UNDER_MAINTENANCE", reviewed.currentMaintenanceStatus());
        assertEquals(admin.getId(), reviewed.reviewedById());
        assertNotNull(reviewed.reviewedAt());
        verify(facilityRepository).save(publicFacility);
    }

    @Test
    void reviewReport_whenRejectedWithReason_storesReasonWithoutModifyingFacility() {
        UUID reportId = UUID.randomUUID();
        DataReport openReport = DataReport.builder()
                .id(reportId)
                .facility(publicFacility)
                .reporter(player)
                .category("WRONG_HOURS")
                .description("Затваря в 20:00")
                .targetField(ReportTargetField.OPENING_HOURS)
                .proposedValue("08:00 - 20:00")
                .status(ReportStatus.OPEN)
                .createdAt(Instant.now())
                .build();

        ReviewDataReportRequest request = new ReviewDataReportRequest(
                ReviewDataReportRequest.ReviewDecision.REJECTED,
                "Проверено на място — работното време остава 07:00 - 22:00",
                null,
                null
        );

        when(appUserRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(dataReportRepository.findByIdWithDetails(reportId)).thenReturn(Optional.of(openReport));
        when(dataReportRepository.save(any(DataReport.class))).thenAnswer(inv -> inv.getArgument(0));

        DataReportDetailDto reviewed = dataReportService.reviewReport(reportId, admin.getEmail(), request);

        assertEquals(ReportStatus.REJECTED, reviewed.status());
        assertEquals("Проверено на място — работното време остава 07:00 - 22:00", reviewed.rejectionReason());
        assertEquals("07:00-22:00", publicFacility.getOpeningHours());
        verify(facilityRepository, never()).save(any());
    }

    @Test
    void reviewReportRejectsCorrectionThatWouldExceedInheritedFacilityField() {
        UUID reportId = UUID.randomUUID();
        DataReport report = DataReport.builder()
                .id(reportId).facility(publicFacility).reporter(player)
                .targetField(ReportTargetField.MAINTENANCE_STATUS).proposedValue("ACTIVE")
                .status(ReportStatus.OPEN).build();
        var request = new ReviewDataReportRequest(ReviewDataReportRequest.ReviewDecision.APPROVED,
                null, null, "x".repeat(51));
        when(appUserRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(dataReportRepository.findByIdWithDetails(reportId)).thenReturn(Optional.of(report));

        var error = assertThrows(BusinessRuleException.class,
                () -> dataReportService.reviewReport(reportId, admin.getEmail(), request));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        assertEquals("INVALID_REPORT_CORRECTION", error.getCode());
        assertEquals(ReportStatus.OPEN, report.getStatus());
        assertEquals("ACTIVE", publicFacility.getMaintenanceStatus());
        verify(facilityRepository, never()).save(any());
        verify(dataReportRepository, never()).save(any());
    }

    @Test
    void reviewReport_whenAlreadyReviewed_throwsConflict() {
        UUID reportId = UUID.randomUUID();
        DataReport closedReport = DataReport.builder()
                .id(reportId)
                .facility(publicFacility)
                .reporter(player)
                .category("MAINTENANCE_ISSUE")
                .description("Вече обработен")
                .status(ReportStatus.APPROVED)
                .createdAt(Instant.now())
                .build();

        ReviewDataReportRequest request = new ReviewDataReportRequest(
                ReviewDataReportRequest.ReviewDecision.REJECTED,
                "Опит за повторна обработка",
                null,
                null
        );

        when(appUserRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(dataReportRepository.findByIdWithDetails(reportId)).thenReturn(Optional.of(closedReport));

        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> dataReportService.reviewReport(reportId, admin.getEmail(), request)
        );

        assertEquals("REPORT_ALREADY_REVIEWED", ex.getCode());
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }
}
