package sportspot.reports.entity;

public enum ReportTargetField {
    MAINTENANCE_STATUS(50),
    OPENING_HOURS(200);

    private final int maximumLength;

    ReportTargetField(int maximumLength) {
        this.maximumLength = maximumLength;
    }

    public boolean acceptsValue(String value) {
        return value != null && !value.isBlank() && value.strip().length() <= maximumLength;
    }
}
