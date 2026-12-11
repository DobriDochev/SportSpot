package sportspot.reports.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import sportspot.common.validation.TextCharacters;
import sportspot.reports.entity.ReportTargetField;

public record CreateDataReportRequest(
        @NotBlank(message = "Категорията на сигнала е задължителна")
        @Size(max = 50, message = "Категорията може да е най-много 50 символа")
        @TextCharacters String category,

        @NotBlank(message = "Описанието на проблема е задължително")
        @Size(max = 2000, message = "Описанието може да е най-много 2000 символа")
        @TextCharacters(multiline = true) String description,

        ReportTargetField targetField,

        @Size(max = 200, message = "Предложената стойност може да е най-много 200 символа")
        @TextCharacters(multiline = true) String proposedValue
) {
    @AssertTrue(message = "Посочете поле и допустима стойност за корекция или пропуснете и двете.")
    public boolean isProposedValueValid() {
        if (targetField == null) {
            return proposedValue == null || proposedValue.isBlank();
        }
        return targetField.acceptsValue(proposedValue);
    }
}
