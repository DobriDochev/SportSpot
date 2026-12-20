package sportspot.weather.service;

import sportspot.weather.model.SportType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record SportWeatherRule(
        SportType sport,
        BigDecimal weightTemp,
        BigDecimal weightWind,
        BigDecimal weightPrecipitation,
        TemperatureThresholds temperature,
        WindThresholds wind,
        PrecipitationThresholds precipitation
) {
    private static final int DIVISION_SCALE = 10;

    public SportWeatherRule {
        Objects.requireNonNull(sport, "sport must not be null");
        Objects.requireNonNull(weightTemp, "weightTemp must not be null");
        Objects.requireNonNull(weightWind, "weightWind must not be null");
        Objects.requireNonNull(weightPrecipitation, "weightPrecipitation must not be null");
        Objects.requireNonNull(temperature, "temperature must not be null");
        Objects.requireNonNull(wind, "wind must not be null");
        Objects.requireNonNull(precipitation, "precipitation must not be null");

        if (weightTemp.compareTo(BigDecimal.ZERO) < 0
                || weightWind.compareTo(BigDecimal.ZERO) < 0
                || weightPrecipitation.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Sport weights must be non-negative for " + sport);
        }

        BigDecimal sum = weightTemp.add(weightWind).add(weightPrecipitation);
        if (sum.compareTo(BigDecimal.ONE) != 0) {
            throw new IllegalArgumentException(
                    "Sum of weights for " + sport + " must be exactly 1.0, but was " + sum);
        }
    }

    public double normalizeTemperature(double tempC) {
        return temperature.normalize(tempC);
    }

    public double normalizeWindSpeed(double windSpeedMs) {
        return wind.normalizeSustainedWind(windSpeedMs);
    }

    public boolean isGustVeto(Double windGustMs) {
        return wind.isGustVeto(windGustMs);
    }

    public double normalizePrecipitation(double precipitationMmPerHour) {
        return precipitation.normalize(precipitationMmPerHour);
    }

    public record TemperatureThresholds(
            double minVeto,
            double optMin,
            double optMax,
            double maxVeto
    ) {
        public TemperatureThresholds {
            if (!(minVeto <= optMin && optMin <= optMax && optMax <= maxVeto)) {
                throw new IllegalArgumentException("Invalid temperature thresholds");
            }
        }

        public double normalize(double tempC) {
            if (tempC < minVeto || tempC > maxVeto) {
                return 0.0;
            }
            if (tempC >= optMin && tempC <= optMax) {
                return 1.0;
            }
            if (tempC < optMin) {
                return linearRatio(tempC - minVeto, optMin - minVeto);
            }
            return linearRatio(maxVeto - tempC, maxVeto - optMax);
        }
    }

    public record WindThresholds(
            double optMax,
            double maxVeto,
            Double gustVetoThreshold
    ) {
        public WindThresholds {
            if (optMax < 0 || maxVeto < optMax) {
                throw new IllegalArgumentException("Invalid wind thresholds");
            }
            if (gustVetoThreshold != null && gustVetoThreshold <= 0) {
                throw new IllegalArgumentException("Invalid gust veto threshold");
            }
        }

        public double normalizeSustainedWind(double windSpeedMs) {
            if (windSpeedMs > maxVeto) {
                return 0.0;
            }
            if (windSpeedMs <= optMax) {
                return 1.0;
            }
            return linearRatio(maxVeto - windSpeedMs, maxVeto - optMax);
        }

        public boolean isGustVeto(Double windGustMs) {
            return gustVetoThreshold != null && windGustMs != null && windGustMs > gustVetoThreshold;
        }
    }

    public record PrecipitationThresholds(
            double optMax,
            double vetoThreshold,
            boolean vetoInclusive
    ) {
        public PrecipitationThresholds {
            if (optMax < 0 || vetoThreshold < optMax) {
                throw new IllegalArgumentException("Invalid precipitation thresholds");
            }
        }

        public double normalize(double precipMmPerHour) {
            boolean isVeto = vetoInclusive
                    ? precipMmPerHour >= vetoThreshold
                    : precipMmPerHour > vetoThreshold;
            if (isVeto) {
                return 0.0;
            }
            if (precipMmPerHour <= optMax) {
                return 1.0;
            }
            return linearRatio(vetoThreshold - precipMmPerHour, vetoThreshold - optMax);
        }
    }

    private static double linearRatio(double numerator, double denominator) {
        if (denominator <= 0.0) {
            return 0.0;
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), DIVISION_SCALE, RoundingMode.HALF_UP)
                .doubleValue();
    }
}