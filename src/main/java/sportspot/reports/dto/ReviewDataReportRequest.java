package sportspot.reports.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import sportspot.reports.entity.ReportTargetField;

public record ReviewDataReportRequest(
        @NotNull(message = "Решението за преглед е задължително")
        ReviewDecision decision,

        @Size(max = 1000, message = "Мотивът за отказ може да е най-много 1000 символа")
        String rejectionReason,

        ReportTargetField targetField,

        @Size(max = 200, message = "Стойността за корекция може да е най-много 200 символа")
        String proposedValue
) {
    public enum ReviewDecision {
        APPROVED,
        REJECTED
    }

    @AssertTrue(message = "При отхвърляне на сигнал (REJECTED) мотивът за отказ е задължителен")
    public boolean isRejectionReasonValid() {
        if (decision != ReviewDecision.REJECTED) {
            return true;
        }
        return rejectionReason != null && !rejectionReason.isBlank();
    }
}