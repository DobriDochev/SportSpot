package sportspot.common.dto;

public record ApiErrorResponse(
        String code,
        String message,
        Object details
) {
}
