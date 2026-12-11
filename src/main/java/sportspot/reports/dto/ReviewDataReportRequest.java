package sportspot.reports.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import sportspot.common.validation.TextCharacters;
import sportspot.reports.entity.ReportTargetField;

public record ReviewDataReportRequest(
        @NotNull(message = "Решението за преглед е задължително")
        ReviewDecision decision,

        @Size(max = 1000, message = "Мотивът за отказ може да е най-много 1000 символа")
        @TextCharacters(multiline = true) String rejectionReason,

        ReportTargetField targetField,

        @Size(max = 200, message = "Стойността за корекция може да е най-много 200 символа")
        @TextCharacters(multiline = true) String proposedValue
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

    @AssertTrue(message = "Стойността за корекция е извън допустимите граници за избраното поле.")
    public boolean isCorrectionValid() {
        return decision != ReviewDecision.APPROVED || proposedValue == null
                || (!proposedValue.isBlank() && (targetField == null || targetField.acceptsValue(proposedValue)));
    }
}
