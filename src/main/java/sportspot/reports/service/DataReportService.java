package sportspot.reports.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.OpeningHours;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;
import sportspot.reports.dto.CreateDataReportRequest;
import sportspot.reports.dto.DataReportDetailDto;
import sportspot.reports.dto.DataReportSummaryDto;
import sportspot.reports.dto.ReviewDataReportRequest;
import sportspot.reports.dto.UpdateReportedFacilityRequest;
import sportspot.reports.mapper.DataReportMapper;
import sportspot.reports.entity.DataReport;
import sportspot.reports.entity.ReportStatus;
import sportspot.reports.entity.ReportTargetField;
import sportspot.reports.repository.DataReportRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DataReportService {
    private static final String ADMIN_ACCESS = "hasRole('ADMIN') and #adminEmail == authentication.name";

    private final DataReportRepository dataReportRepository;
    private final FacilityRepository facilityRepository;
    private final AppUserRepository appUserRepository;
    private final DataReportMapper dataReportMapper;

    public DataReportService(
            DataReportRepository dataReportRepository,
            FacilityRepository facilityRepository,
            AppUserRepository appUserRepository,
            DataReportMapper dataReportMapper
    ) {
        this.dataReportRepository = dataReportRepository;
        this.facilityRepository = facilityRepository;
        this.appUserRepository = appUserRepository;
        this.dataReportMapper = dataReportMapper;
    }

    @Transactional
    public DataReportDetailDto createReport(UUID facilityId, UUID reporterId, CreateDataReportRequest request) {
        AppUser reporter = appUserRepository.findById(reporterId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Потребителят не е намерен"));

        if (reporter.getRole() != Role.PLAYER) {
            throw new BusinessRuleException(
                    "FORBIDDEN_ROLE",
                    "Само потребители с роля PLAYER могат да подават сигнали за неточности",
                    HttpStatus.FORBIDDEN
            );
        }

        Facility facility = facilityRepository.findActiveByIdWithDetails(facilityId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "FACILITY_NOT_FOUND",
                        "Спортен обект с идентификатор " + facilityId + " не е намерен"
                ));

        if (!request.isProposedValueValid()) {
            throw invalidCorrection();
        }

        DataReport report = DataReport.builder()
                .facility(facility)
                .reporter(reporter)
                .category(request.category().trim())
                .description(request.description().trim())
                .targetField(request.targetField())
                .proposedValue(request.targetField() != null ? request.proposedValue().strip() : null)
                .status(ReportStatus.OPEN)
                .build();

        DataReport saved = dataReportRepository.save(report);
        return dataReportMapper.toDetailDto(saved);
    }

    @PreAuthorize(ADMIN_ACCESS)
    public List<DataReportSummaryDto> getAllReports(ReportStatus status, String adminEmail) {
        requireActiveAdmin(adminEmail);
        return dataReportRepository.findAllWithDetailsByStatus(status).stream()
                .map(dataReportMapper::toSummaryDto)
                .toList();
    }

    @PreAuthorize(ADMIN_ACCESS)
    public DataReportDetailDto getReportById(UUID reportId, String adminEmail) {
        requireActiveAdmin(adminEmail);
        DataReport report = dataReportRepository.findByIdWithDetails(reportId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "REPORT_NOT_FOUND",
                        "Сигнал с идентификатор " + reportId + " не е намерен"
                ));
        return dataReportMapper.toDetailDto(report);
    }

    @PreAuthorize(ADMIN_ACCESS)
    @Transactional
    public DataReportDetailDto reviewReport(UUID reportId, String adminEmail, ReviewDataReportRequest request) {
        AppUser admin = requireActiveAdmin(adminEmail);

        DataReport report = dataReportRepository.findByIdWithDetails(reportId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "REPORT_NOT_FOUND",
                        "Сигнал с идентификатор " + reportId + " не е намерен"
                ));

        if (report.getStatus() != ReportStatus.OPEN) {
            throw new BusinessRuleException(
                    "REPORT_ALREADY_REVIEWED",
                    "Сигналът вече е обработен със статус " + report.getStatus(),
                    HttpStatus.CONFLICT
            );
        }

        if (request.decision() == ReviewDataReportRequest.ReviewDecision.REJECTED) {
            if (request.rejectionReason() == null || request.rejectionReason().isBlank()) {
                throw new BusinessRuleException(
                        "REJECTION_REASON_REQUIRED",
                        "При отхвърляне на сигнал мотивът за отказ е задължителен",
                        HttpStatus.BAD_REQUEST
                );
            }
            report.setStatus(ReportStatus.REJECTED);
            report.setRejectionReason(request.rejectionReason().trim());
        } else {
            ReportTargetField fieldToApply = request.targetField() != null
                    ? request.targetField()
                    : report.getTargetField();
            String valueToApply = request.proposedValue() != null
                    ? request.proposedValue().strip()
                    : report.getProposedValue();

            if (fieldToApply != null || request.proposedValue() != null) {
                if (fieldToApply == null || !fieldToApply.acceptsValue(valueToApply)) {
                    throw invalidCorrection();
                }
                String normalizedValue = valueToApply.strip();
                applyCorrectionToFacility(report.getFacility(), fieldToApply, normalizedValue);
                report.setTargetField(fieldToApply);
                report.setProposedValue(normalizedValue);
            }

            report.setStatus(ReportStatus.APPROVED);
            report.setRejectionReason(null);
        }

        report.setReviewedBy(admin);
        report.setReviewedAt(Instant.now());

        DataReport updated = dataReportRepository.save(report);
        return dataReportMapper.toDetailDto(updated);
    }

    @PreAuthorize(ADMIN_ACCESS)
    @Transactional
    public DataReportDetailDto updateReportedFacility(UUID reportId, String adminEmail,
                                                      UpdateReportedFacilityRequest request) {
        requireActiveAdmin(adminEmail);
        DataReport report = dataReportRepository.findByIdWithDetails(reportId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "REPORT_NOT_FOUND",
                        "Сигнал с идентификатор " + reportId + " не е намерен"
                ));

        Facility facility = report.getFacility();
        if (request.openingHoursByDay() != null) {
            facility.setOpeningHoursByDay(OpeningHours.parseDays(request.openingHoursByDay()));
        }
        if (request.maintenanceStatus() != null) {
            facility.setMaintenanceStatus(request.maintenanceStatus());
        }
        facilityRepository.save(facility);
        return dataReportMapper.toDetailDto(report);
    }

    private static BusinessRuleException invalidCorrection() {
        return new BusinessRuleException("INVALID_REPORT_CORRECTION",
                "Посочете поле и допустима стойност за корекция.", HttpStatus.BAD_REQUEST);
    }

    private AppUser requireActiveAdmin(String email) {
        return appUserRepository.findByEmail(email)
                .filter(account -> account.isActive() && account.getRole() == Role.ADMIN)
                .orElseThrow(() -> new BusinessRuleException("FORBIDDEN_ROLE",
                        "Само активен администратор може да разглежда и обработва сигнали",
                        HttpStatus.FORBIDDEN));
    }

    private void applyCorrectionToFacility(Facility facility, ReportTargetField field, String newValue) {
        switch (field) {
            case MAINTENANCE_STATUS -> facility.setMaintenanceStatus(newValue);
            case OPENING_HOURS -> facility.setOpeningHoursByDay(OpeningHours.parse(newValue));
        }
        facilityRepository.save(facility);
    }
}
