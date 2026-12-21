package sportspot.weather.service;

import org.springframework.stereotype.Service;
import sportspot.weather.model.HourlyWeatherScore;
import sportspot.weather.model.IntervalWeatherScore;
import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherHour;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.model.WeatherStatus;
import sportspot.weather.service.WeatherFallbackPolicy.ResolvedFactor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class WeatherScoringService {

    public static final double GREEN_THRESHOLD_PERCENT = 70.0;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int SCORE_SCALE = 4;

    private final SportWeatherRuleRegistry ruleRegistry;
    private final WeatherFallbackPolicy fallbackPolicy;

    public WeatherScoringService(
            SportWeatherRuleRegistry ruleRegistry,
            WeatherFallbackPolicy fallbackPolicy
    ) {
        this.ruleRegistry = ruleRegistry;
        this.fallbackPolicy = fallbackPolicy;
    }

    public HourlyWeatherScore evaluateHour(SportType sport, WeatherHour hour) {
        Objects.requireNonNull(sport, "sport must not be null");
        Objects.requireNonNull(hour, "hour must not be null");

        SportWeatherRule rule = ruleRegistry.getRule(sport);
        List<String> riskFactors = new ArrayList<>();
        List<String> fallbackNotes = new ArrayList<>();

        ResolvedFactor tempResolved = fallbackPolicy.resolveFactor(
                hour.temperatureC(), rule::normalizeTemperature);
        double t = tempResolved.value();
        if (tempResolved.fallbackApplied()) {
            fallbackNotes.add("Липсват данни за температура — използвана е неутрална стойност F=0.8.");
        } else if (t == 0.0) {
            riskFactors.add(String.format("Неподходяща температура (%.1f °C)", hour.temperatureC()));
        }

        double w;
        if (rule.isGustVeto(hour.windGustMs())) {
            w = 0.0;
            riskFactors.add(String.format("Опасни пориви на вятъра (%.1f m/s)", hour.windGustMs()));
        } else {
            ResolvedFactor windResolved = fallbackPolicy.resolveFactor(
                    hour.windSpeedMs(), rule::normalizeWindSpeed);
            w = windResolved.value();
            if (windResolved.fallbackApplied()) {
                fallbackNotes.add("Липсват данни за вятър — използвана е неутрална стойност F=0.8.");
            } else if (w == 0.0) {
                riskFactors.add(String.format("Силен вятър (%.1f m/s)", hour.windSpeedMs()));
            }
        }

        ResolvedFactor precipResolved = fallbackPolicy.resolveFactor(
                hour.precipitationMmPerHour(), rule::normalizePrecipitation);
        double p = precipResolved.value();
        if (precipResolved.fallbackApplied()) {
            fallbackNotes.add("Липсват данни за валежи — използвана е неутрална стойност F=0.8.");
        } else if (p == 0.0) {
            riskFactors.add(String.format("Валежи (%.1f mm/h)", hour.precipitationMmPerHour()));
        }

        double scorePercent = calculateScorePercent(rule, t, w, p);
        boolean hasCriticalVeto = (t == 0.0 || w == 0.0 || p == 0.0);
        SuitabilityStatus status = (!hasCriticalVeto && scorePercent >= GREEN_THRESHOLD_PERCENT)
                ? SuitabilityStatus.GREEN
                : SuitabilityStatus.RED;

        if (status == SuitabilityStatus.RED && !hasCriticalVeto) {
            riskFactors.add("Ниска комбинирана оценка (< 70%)");
        }

        return new HourlyWeatherScore(
                hour.timestampUtc(),
                scorePercent,
                t,
                w,
                p,
                hasCriticalVeto,
                status,
                riskFactors,
                fallbackNotes
        );
    }

    public IntervalWeatherScore evaluateInterval(SportType sport, List<WeatherHour> hours) {
        Objects.requireNonNull(sport, "sport must not be null");
        if (hours == null || hours.isEmpty()) {
            return new IntervalWeatherScore(
                    sport,
                    SuitabilityStatus.NEUTRAL,
                    null,
                    false,
                    List.of(),
                    List.of(),
                    "Липсва метеорологична прогноза за избрания интервал.",
                    List.of()
            );
        }

        List<HourlyWeatherScore> hourlyScores = hours.stream()
                .map(h -> evaluateHour(sport, h))
                .toList();

        HourlyWeatherScore lowestScoreHour = hourlyScores.stream()
                .min(Comparator.comparingDouble(HourlyWeatherScore::scorePercent)
                        .thenComparing(HourlyWeatherScore::hasCriticalVeto, Comparator.reverseOrder()))
                .orElseThrow();

        boolean anyHourRed = hourlyScores.stream()
                .anyMatch(h -> h.status() == SuitabilityStatus.RED);

        SuitabilityStatus intervalStatus = anyHourRed ? SuitabilityStatus.RED : SuitabilityStatus.GREEN;
        boolean recommendIndoor = (intervalStatus == SuitabilityStatus.RED);

        List<String> rawRisks = hourlyScores.stream()
                .flatMap(hs -> hs.riskFactors().stream())
                .toList();
        List<String> allRisks = deduplicateRiskFactors(rawRisks);

        Set<String> allFallbackNotes = new LinkedHashSet<>();
        for (HourlyWeatherScore hs : hourlyScores) {
            allFallbackNotes.addAll(hs.fallbackNotes());
        }

        String explanation = buildExplanation(
                intervalStatus, lowestScoreHour.scorePercent(), allRisks, allFallbackNotes);

        return new IntervalWeatherScore(
                sport,
                intervalStatus,
                lowestScoreHour.scorePercent(),
                recommendIndoor,
                allRisks,
                List.copyOf(allFallbackNotes),
                explanation,
                hourlyScores
        );
    }

    public IntervalWeatherScore evaluateInterval(SportType sport, WeatherIntervalResult intervalResult) {
        Objects.requireNonNull(sport, "sport must not be null");
        Objects.requireNonNull(intervalResult, "intervalResult must not be null");

        if (intervalResult.status() == WeatherStatus.NEUTRAL || !intervalResult.forecastAvailable()) {
            String message = intervalResult.message() != null
                    ? intervalResult.message()
                    : "Метеорологичната прогноза временно не е налична.";
            return new IntervalWeatherScore(
                    sport,
                    SuitabilityStatus.NEUTRAL,
                    null,
                    false,
                    List.of(),
                    List.of(),
                    message,
                    List.of()
            );
        }

        return evaluateInterval(sport, intervalResult.hours());
    }

    private static double calculateScorePercent(
            SportWeatherRule rule,
            double t,
            double w,
            double p
    ) {
        BigDecimal weightedSum = rule.weightTemp().multiply(BigDecimal.valueOf(t))
                .add(rule.weightWind().multiply(BigDecimal.valueOf(w)))
                .add(rule.weightPrecipitation().multiply(BigDecimal.valueOf(p)));

        return weightedSum.multiply(HUNDRED)
                .setScale(SCORE_SCALE, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private static String buildExplanation(
            SuitabilityStatus status,
            double scorePercent,
            Collection<String> risks,
            Set<String> fallbackNotes
    ) {
        StringBuilder sb = new StringBuilder();
        if (status == SuitabilityStatus.GREEN) {
            sb.append(String.format("Подходящо за открито (оценка %.0f%%).", scorePercent));
        } else {
            sb.append(String.format("Неподходящо за открито (оценка %.0f%%). Препоръчва се закрит терен.", scorePercent));
            if (!risks.isEmpty()) {
                sb.append(" Рискови фактори: ").append(String.join("; ", risks)).append(".");
            }
        }
        if (!fallbackNotes.isEmpty()) {
            sb.append(" ").append(String.join(" ", fallbackNotes));
        }
        return sb.toString();
    }
    public static List<String> deduplicateRiskFactors(Collection<String> risks) {
        if (risks == null || risks.isEmpty()) {
            return List.of();
        }
        Map<String, String> byCategory = new LinkedHashMap<>();
        for (String risk : risks) {
            if (risk == null || risk.isBlank()) {
                continue;
            }
            String category = extractRiskCategory(risk);
            byCategory.merge(category, risk, WeatherScoringService::pickMoreSevereRisk);
        }
        return List.copyOf(byCategory.values());
    }

    private static String extractRiskCategory(String risk) {
        int idx = risk.indexOf(" (");
        return idx > 0 ? risk.substring(0, idx) : risk;
    }

    private static String pickMoreSevereRisk(String existing, String candidate) {
        Double existingVal = extractNumericValue(existing);
        Double candidateVal = extractNumericValue(candidate);
        if (existingVal == null || candidateVal == null) {
            return existing;
        }
        if (existing.startsWith("Неподходяща температура")) {
            return Math.abs(candidateVal - 20.0) > Math.abs(existingVal - 20.0) ? candidate : existing;
        }
        return candidateVal > existingVal ? candidate : existing;
    }

    private static Double extractNumericValue(String risk) {
        int open = risk.indexOf('(');
        if (open < 0) {
            return null;
        }
        StringBuilder num = new StringBuilder();
        for (int i = open + 1; i < risk.length(); i++) {
            char ch = risk.charAt(i);
            if (Character.isDigit(ch) || ch == '-' || ch == '.' || ch == ',') {
                num.append(ch == ',' ? '.' : ch);
            } else if (!num.isEmpty()) {
                break;
            }
        }
        if (num.isEmpty() || "-".contentEquals(num)) {
            return null;
        }
        try {
            return Double.parseDouble(num.toString());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
