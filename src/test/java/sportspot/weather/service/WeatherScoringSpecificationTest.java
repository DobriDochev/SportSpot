package sportspot.weather.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import sportspot.weather.model.HourlyWeatherScore;
import sportspot.weather.model.IntervalWeatherScore;
import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherHour;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WeatherScoringSpecificationTest {

    private static final Instant H1 = Instant.parse("2026-11-23T12:00:00Z");
    private static final Instant H2 = Instant.parse("2026-11-23T13:00:00Z");
    private static final Instant H3 = Instant.parse("2026-11-23T14:00:00Z");

    private WeatherScoringService scoringService;

    @BeforeEach
    void setUp() {
        scoringService = new WeatherScoringService(
                new SportWeatherRuleRegistry(),
                new WeatherFallbackPolicy()
        );
    }

    // --- Table Tennis (wT=0.2, wW=0.5, wP=0.3) ---

    @ParameterizedTest(name = "Table Tennis temp={0}°C -> T={1}, status={2}")
    @CsvSource({
            "13.9, 0.0,   RED",
            "14.0, 0.0,   RED",
            "14.1, 0.025, GREEN",
            "16.0, 0.5,   GREEN",
            "18.0, 1.0,   GREEN",
            "21.0, 1.0,   GREEN",
            "24.0, 1.0,   GREEN",
            "26.0, 0.5,   GREEN",
            "28.0, 0.0,   RED",
            "28.1, 0.0,   RED"
    })
    void tableTennis_temperatureBoundariesAndInterpolation(
            double tempC, double expectedT, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(H1, tempC, 1.0, 2.0, 0.0));

        assertThat(score.temperatureFactor()).isCloseTo(expectedT, within(1e-6));
        assertThat(score.status()).isEqualTo(expectedStatus);
        assertThat(score.hasCriticalVeto()).isEqualTo(expectedT == 0.0);
    }

    @ParameterizedTest(name = "Table Tennis wind={0} m/s, gusts={1} m/s -> W={2}, S={3}%, status={4}")
    @CsvSource({
            "0.0, 2.0, 1.0,  100.0, GREEN",
            "2.0, 6.0, 1.0,  100.0, GREEN",
            "3.0, 4.0, 0.5,  75.0,  GREEN",
            "3.1, 4.0, 0.45, 72.5,  GREEN",
            "3.2, 4.5, 0.4,  70.0,  GREEN",  // КП-02
            "3.3, 4.5, 0.35, 67.5,  RED",    // S < 70% without veto
            "4.0, 5.0, 0.0,  50.0,  RED",
            "4.1, 5.0, 0.0,  50.0,  RED",
            "5.2, 5.5, 0.0,  50.0,  RED",    // КП-01
            "1.0, 6.1, 0.0,  50.0,  RED"     // Gust > 6.0 veto
    })
    void tableTennis_windAndGustBoundariesAndInterpolation(
            double windMs, double gustMs, double expectedW, double expectedScore, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(H1, 21.0, windMs, gustMs, 0.0));

        assertThat(score.windFactor()).isCloseTo(expectedW, within(1e-6));
        assertThat(score.scorePercent()).isCloseTo(expectedScore, within(1e-4));
        assertThat(score.status()).isEqualTo(expectedStatus);
    }

    @ParameterizedTest(name = "Table Tennis precip={0} mm/h -> P={1}, status={2}")
    @CsvSource({
            "0.0,  1.0, GREEN",
            "0.01, 0.0, RED",
            "0.5,  0.0, RED"
    })
    void tableTennis_precipitationBoundaries(
            double precip, double expectedP, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(H1, 21.0, 1.0, 2.0, precip));

        assertThat(score.precipitationFactor()).isEqualTo(expectedP);
        assertThat(score.status()).isEqualTo(expectedStatus);
    }

    // --- Mini Football (wT=0.3, wW=0.2, wP=0.5) ---

    @ParameterizedTest(name = "Mini Football temp={0}°C -> T={1}, status={2}")
    @CsvSource({
            "4.9,  0.0, RED",
            "5.0,  0.0, RED",
            "8.5,  0.5, GREEN",
            "12.0, 1.0, GREEN",
            "25.0, 1.0, GREEN",
            "29.5, 0.5, GREEN",
            "34.0, 0.0, RED",
            "34.1, 0.0, RED"
    })
    void miniFootball_temperatureBoundariesAndInterpolation(
            double tempC, double expectedT, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.MINI_FOOTBALL, new WeatherHour(H1, tempC, 3.0, 5.0, 0.0));

        assertThat(score.temperatureFactor()).isCloseTo(expectedT, within(1e-6));
        assertThat(score.status()).isEqualTo(expectedStatus);
    }

    @ParameterizedTest(name = "Mini Football wind={0} m/s, gusts={1} m/s -> W={2}, status={3}")
    @CsvSource({
            "0.0,  5.0,  1.0, GREEN",
            "5.0,  8.0,  1.0, GREEN",
            "3.0,  15.0, 1.0, GREEN", // Gusts do NOT trigger veto for mini football
            "7.5,  10.0, 0.5, GREEN",
            "10.0, 12.0, 0.0, RED",
            "10.1, 12.0, 0.0, RED"
    })
    void miniFootball_windBoundariesAndGustIndependence(
            double windMs, double gustMs, double expectedW, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.MINI_FOOTBALL, new WeatherHour(H1, 18.0, windMs, gustMs, 0.0));

        assertThat(score.windFactor()).isCloseTo(expectedW, within(1e-6));
        assertThat(score.status()).isEqualTo(expectedStatus);
    }

    @ParameterizedTest(name = "Mini Football precip={0} mm/h -> P={1}, S={2}%, status={3}")
    @CsvSource({
            "0.0,  1.0,          100.0,  GREEN",
            "0.75, 0.5,          75.0,   GREEN",
            "1.2,  0.2,          60.0,   RED",   // S < 70% even though P > 0
            "1.49, 0.0066666667, 50.3333, RED",  // Strictly < 1.5 -> not vetoed yet
            "1.5,  0.0,          50.0,   RED",   // >= 1.5 triggers veto
            "2.1,  0.0,          50.0,   RED"    // КП-03
    })
    void miniFootball_precipitationBoundariesAndInterpolation(
            double precip, double expectedP, double expectedScore, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.MINI_FOOTBALL, new WeatherHour(H1, 18.0, 3.0, 4.0, precip));

        assertThat(score.precipitationFactor()).isCloseTo(expectedP, within(1e-6));
        assertThat(score.scorePercent()).isCloseTo(expectedScore, within(1e-3));
        assertThat(score.status()).isEqualTo(expectedStatus);
        assertThat(score.hasCriticalVeto()).isEqualTo(precip >= 1.5);
    }

    // --- Basketball (wT=0.3, wW=0.3, wP=0.4) ---

    @ParameterizedTest(name = "Basketball temp={0}°C -> T={1}, status={2}")
    @CsvSource({
            "9.9,  0.0, RED",
            "10.0, 1.0, GREEN",
            "21.0, 1.0, GREEN",
            "32.0, 1.0, GREEN",
            "32.1, 0.0, RED"
    })
    void basketball_temperatureBoundaries(
            double tempC, double expectedT, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(H1, tempC, 2.0, 3.0, 0.0));

        assertThat(score.temperatureFactor()).isEqualTo(expectedT);
        assertThat(score.status()).isEqualTo(expectedStatus);
    }

    @ParameterizedTest(name = "Basketball wind={0} m/s, gusts={1} m/s -> W={2}, S={3}%, status={4}")
    @CsvSource({
            "0.0, 3.0,  1.0, 100.0, GREEN",
            "4.0, 12.0, 1.0, 100.0, GREEN", // Gusts do NOT trigger veto for basketball
            "5.5, 8.0,  0.5, 85.0,  GREEN",
            "7.0, 9.0,  0.0, 70.0,  RED",
            "7.1, 9.0,  0.0, 70.0,  RED"
    })
    void basketball_windBoundariesAndGustIndependence(
            double windMs, double gustMs, double expectedW, double expectedScore, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(H1, 22.0, windMs, gustMs, 0.0));

        assertThat(score.windFactor()).isCloseTo(expectedW, within(1e-6));
        assertThat(score.scorePercent()).isCloseTo(expectedScore, within(1e-4));
        assertThat(score.status()).isEqualTo(expectedStatus);
    }

    @ParameterizedTest(name = "Basketball precip={0} mm/h -> P={1}, S={2}%, status={3}")
    @CsvSource({
            "0.0,  1.0, 100.0, GREEN",
            "0.01, 0.0, 60.0,  RED",
            "0.3,  0.0, 60.0,  RED"
    })
    void basketball_precipitationBoundaries(
            double precip, double expectedP, double expectedScore, SuitabilityStatus expectedStatus) {
        HourlyWeatherScore score = scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(H1, 22.0, 2.0, 3.0, precip));

        assertThat(score.precipitationFactor()).isEqualTo(expectedP);
        assertThat(score.scorePercent()).isCloseTo(expectedScore, within(1e-4));
        assertThat(score.status()).isEqualTo(expectedStatus);
    }

    // --- Multi-hour interval & КП-10 ---

    @Test
    void multiHourInterval_allGreen_returnsLowestHourlyScoreAndGreen() {
        WeatherHour hour1 = new WeatherHour(H1, 21.0, 2.0, 3.0, 0.0); // 100%
        WeatherHour hour2 = new WeatherHour(H2, 21.0, 3.0, 4.0, 0.0); // 75%
        WeatherHour hour3 = new WeatherHour(H3, 21.0, 2.5, 3.5, 0.0); // 87.5%

        IntervalWeatherScore interval = scoringService.evaluateInterval(
                SportType.TABLE_TENNIS, List.of(hour1, hour2, hour3));

        assertThat(interval.status()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(interval.scorePercent()).isEqualTo(75.0);
        assertThat(interval.recommendIndoor()).isFalse();
    }

    @Test
    void kp10_multiHourTableTennis_secondHourGustVeto_turnsWholeIntervalRedWithLowestScore() {
        // Hour 1: 21C, wind 2.8 -> W=0.6 -> S=80% (GREEN)
        WeatherHour hour1 = new WeatherHour(H1, 21.0, 2.8, 4.0, 0.0);
        // Hour 2: gusts 6.5 m/s -> W=0 -> S=50% (RED)
        WeatherHour hour2 = new WeatherHour(H2, 21.0, 1.5, 6.5, 0.0);

        IntervalWeatherScore interval = scoringService.evaluateInterval(
                SportType.TABLE_TENNIS, List.of(hour1, hour2));

        assertThat(interval.status()).isEqualTo(SuitabilityStatus.RED);
        assertThat(interval.scorePercent()).isEqualTo(50.0);
        assertThat(interval.recommendIndoor()).isTrue();
        assertThat(interval.hourlyBreakdown()).hasSize(2);
        assertThat(interval.hourlyBreakdown().get(0).status()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(interval.hourlyBreakdown().get(1).status()).isEqualTo(SuitabilityStatus.RED);
    }

    @Test
    void multiHourInterval_scoreBelow70WithoutVetoInOneHour_turnsWholeIntervalRed() {
        WeatherHour hour1 = new WeatherHour(H1, 21.0, 2.0, 3.0, 0.0); // 100% GREEN
        WeatherHour hour2 = new WeatherHour(H2, 21.0, 3.3, 4.0, 0.0); // 67.5% RED (no veto)

        IntervalWeatherScore interval = scoringService.evaluateInterval(
                SportType.TABLE_TENNIS, List.of(hour1, hour2));

        assertThat(interval.status()).isEqualTo(SuitabilityStatus.RED);
        assertThat(interval.scorePercent()).isEqualTo(67.5);
        assertThat(interval.recommendIndoor()).isTrue();
    }

    // --- Missing single factor F=0.8 isolation ---

    @Test
    void missingSingleFactor_applies08OnlyToMissingFactorAndAffectedHour() {
        // Hour 1: missing temperature only -> T=0.8, W=1.0, P=1.0 -> S = (0.2*0.8 + 0.5 + 0.3)*100 = 96%
        WeatherHour hour1MissingTemp = new WeatherHour(H1, null, 2.0, 3.0, 0.0);
        // Hour 2: all fields present -> T=1.0, W=0.5, P=1.0 -> S = (0.2 + 0.25 + 0.3)*100 = 75%
        WeatherHour hour2Complete = new WeatherHour(H2, 21.0, 3.0, 4.0, 0.0);

        IntervalWeatherScore result = scoringService.evaluateInterval(
                SportType.TABLE_TENNIS, List.of(hour1MissingTemp, hour2Complete));

        HourlyWeatherScore first = result.hourlyBreakdown().get(0);
        assertThat(first.temperatureFactor()).isEqualTo(0.8);
        assertThat(first.windFactor()).isEqualTo(1.0);
        assertThat(first.precipitationFactor()).isEqualTo(1.0);
        assertThat(first.scorePercent()).isEqualTo(96.0);

        HourlyWeatherScore second = result.hourlyBreakdown().get(1);
        assertThat(second.temperatureFactor()).isEqualTo(1.0);
        assertThat(second.windFactor()).isEqualTo(0.5);
        assertThat(second.precipitationFactor()).isEqualTo(1.0);
        assertThat(second.scorePercent()).isEqualTo(75.0);

        assertThat(result.scorePercent()).isEqualTo(75.0);
        assertThat(result.status()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(result.fallbackNotes()).hasSize(1);
    }

    @Test
    void missingWindOrPrecipitation_applies08OnlyToThatFactor() {
        HourlyWeatherScore missingWind = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(H1, 21.0, null, 3.0, 0.0));
        assertThat(missingWind.temperatureFactor()).isEqualTo(1.0);
        assertThat(missingWind.windFactor()).isEqualTo(0.8);
        assertThat(missingWind.precipitationFactor()).isEqualTo(1.0);
        assertThat(missingWind.scorePercent()).isEqualTo(90.0);

        HourlyWeatherScore missingPrecip = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(H1, 21.0, 2.0, 3.0, null));
        assertThat(missingPrecip.temperatureFactor()).isEqualTo(1.0);
        assertThat(missingPrecip.windFactor()).isEqualTo(1.0);
        assertThat(missingPrecip.precipitationFactor()).isEqualTo(0.8);
        assertThat(missingPrecip.scorePercent()).isEqualTo(94.0);
    }
}