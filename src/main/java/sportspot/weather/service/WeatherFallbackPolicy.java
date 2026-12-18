package sportspot.weather.service;

import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

@Component
public class WeatherFallbackPolicy {

    public static final double MISSING_FACTOR_VALUE = 0.8;

    public ResolvedFactor resolveFactor(Double rawValue, DoubleUnaryOperator sportNormalizer) {
        Objects.requireNonNull(sportNormalizer, "sportNormalizer must not be null");
        if (rawValue == null || !Double.isFinite(rawValue)) {
            return new ResolvedFactor(MISSING_FACTOR_VALUE, true);
        }
        return new ResolvedFactor(sportNormalizer.applyAsDouble(rawValue), false);
    }

    public record ResolvedFactor(double value, boolean fallbackApplied) {
    }
}