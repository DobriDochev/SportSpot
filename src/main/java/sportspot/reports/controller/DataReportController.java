package sportspot.reports.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.identity.model.AppUser;
import sportspot.identity.repository.AppUserRepository;
import sportspot.reports.dto.CreateDataReportRequest;
import sportspot.reports.dto.DataReportDetailDto;
import sportspot.reports.dto.DataReportSummaryDto;
import sportspot.reports.dto.ReviewDataReportRequest;
import sportspot.reports.dto.UpdateReportedFacilityRequest;
import sportspot.reports.entity.ReportStatus;
import sportspot.reports.service.DataReportService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class DataReportController {

    private final DataReportService dataReportService;
    private final AppUserRepository appUserRepository;

    public DataReportController(DataReportService dataReportService, AppUserRepository appUserRepository) {
        this.dataReportService = dataReportService;
        this.appUserRepository = appUserRepository;
    }

    @PostMapping("/facilities/{id}/reports")
    public ResponseEntity<DataReportDetailDto> createReport(
            @PathVariable("id") UUID facilityId,
            @Valid @RequestBody CreateDataReportRequest request,
            Authentication authentication
    ) {
        AppUser currentUser = resolveCurrentUser(authentication);
        DataReportDetailDto created = dataReportService.createReport(facilityId, currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/admin/reports")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<DataReportSummaryDto>> getAllReports(
            @RequestParam(required = false) ReportStatus status, Authentication authentication
    ) {
        return ResponseEntity.ok(dataReportService.getAllReports(status, authentication.getName()));
    }

    @GetMapping("/admin/reports/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DataReportDetailDto> getReportById(@PathVariable("id") UUID reportId,
                                                           Authentication authentication) {
        return ResponseEntity.ok(dataReportService.getReportById(reportId, authentication.getName()));
    }

    @PatchMapping("/admin/reports/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DataReportDetailDto> reviewReport(
            @PathVariable("id") UUID reportId,
            @Valid @RequestBody ReviewDataReportRequest request,
            Authentication authentication
    ) {
        DataReportDetailDto reviewed = dataReportService.reviewReport(reportId, authentication.getName(), request);
        return ResponseEntity.ok(reviewed);
    }

    @PatchMapping("/admin/reports/{id}/facility")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DataReportDetailDto> updateReportedFacility(
            @PathVariable("id") UUID reportId,
            @Valid @RequestBody UpdateReportedFacilityRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                dataReportService.updateReportedFacility(reportId, authentication.getName(), request));
    }

    private AppUser resolveCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new BusinessRuleException(
                    "UNAUTHORIZED",
                    "Изисква се автентикация",
                    HttpStatus.UNAUTHORIZED
            );
        }
        return appUserRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Потребителят не е намерен"));
    }
}
