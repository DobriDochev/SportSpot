package sportspot.weather.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sportspot.weather.model.HourlyWeatherScore;
import sportspot.weather.model.IntervalWeatherScore;
import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherHour;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.model.WeatherStatus;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WeatherScoringServiceTest {

    private static final Instant T1 = Instant.parse("2026-11-22T14:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-22T15:00:00Z");

    private WeatherScoringService scoringService;

    @BeforeEach
    void setUp() {
        scoringService = new WeatherScoringService(
                new SportWeatherRuleRegistry(),
                new WeatherFallbackPolicy()
        );
    }

    @Test
    void kp01_tableTennis_windAbove4ms_triggersVetoAndRedStatusWith50Percent() {
        WeatherHour hour = new WeatherHour(T1, 21.0, 5.2, 5.5, 0.0);

        HourlyWeatherScore score = scoringService.evaluateHour(SportType.TABLE_TENNIS, hour);

        assertThat(score.windFactor()).isZero();
        assertThat(score.scorePercent()).isEqualTo(50.0);
        assertThat(score.hasCriticalVeto()).isTrue();
        assertThat(score.status()).isEqualTo(SuitabilityStatus.RED);
        assertThat(score.riskFactors()).anyMatch(r -> r.contains("вятър"));
    }

    @Test
    void kp02_tableTennis_21C_0mm_32msWind_returnsW04_S70_andGreenStatus() {
        WeatherHour hour = new WeatherHour(T1, 21.0, 3.2, 4.5, 0.0);

        HourlyWeatherScore score = scoringService.evaluateHour(SportType.TABLE_TENNIS, hour);

        assertThat(score.temperatureFactor()).isEqualTo(1.0);
        assertThat(score.windFactor()).isEqualTo(0.4);
        assertThat(score.precipitationFactor()).isEqualTo(1.0);
        assertThat(score.scorePercent()).isEqualTo(70.0);
        assertThat(score.hasCriticalVeto()).isFalse();
        assertThat(score.status()).isEqualTo(SuitabilityStatus.GREEN);
    }

    @Test
    void kp03_miniFootball_rain21mm_triggersVetoAndRedStatusWith50Percent() {
        WeatherHour hour = new WeatherHour(T1, 18.0, 3.0, 4.0, 2.1);

        HourlyWeatherScore score = scoringService.evaluateHour(SportType.MINI_FOOTBALL, hour);

        assertThat(score.temperatureFactor()).isEqualTo(1.0);
        assertThat(score.windFactor()).isEqualTo(1.0);
        assertThat(score.precipitationFactor()).isZero();
        assertThat(score.scorePercent()).isEqualTo(50.0);
        assertThat(score.hasCriticalVeto()).isTrue();
        assertThat(score.status()).isEqualTo(SuitabilityStatus.RED);
    }

    @Test
    void basketball_rain03mm_triggersSlipperySurfaceVeto() {
        WeatherHour hour = new WeatherHour(T1, 22.0, 2.0, 3.0, 0.3);

        HourlyWeatherScore score = scoringService.evaluateHour(SportType.BASKETBALL, hour);

        assertThat(score.precipitationFactor()).isZero();
        assertThat(score.scorePercent()).isEqualTo(60.0);
        assertThat(score.hasCriticalVeto()).isTrue();
        assertThat(score.status()).isEqualTo(SuitabilityStatus.RED);
    }

    @Test
    void kp10_multiHourInterval_usesLowestScoreAndMarksRedIfAnyHourHasGustVeto() {
        // Hour 1: 21C, wind 2.8 -> W = (4-2.8)/2 = 0.6 -> S = (0.2 + 0.3 + 0.3)*100 = 80% (GREEN)
        WeatherHour hour1 = new WeatherHour(T1, 21.0, 2.8, 4.0, 0.0);
        // Hour 2: gusts 6.5 m/s (> 6 m/s) -> W = 0 -> S = 50% (RED)
        WeatherHour hour2 = new WeatherHour(T2, 21.0, 1.5, 6.5, 0.0);

        IntervalWeatherScore result = scoringService.evaluateInterval(
                SportType.TABLE_TENNIS, List.of(hour1, hour2));

        assertThat(result.scorePercent()).isEqualTo(50.0);
        assertThat(result.status()).isEqualTo(SuitabilityStatus.RED);
        assertThat(result.recommendIndoor()).isTrue();
        assertThat(result.riskFactors()).anyMatch(r -> r.contains("6.5"));
    }

    @Test
    void tableTennis_highScoreWithTemperatureVeto_stillReturnsRedStatus() {
        // Temp 12°C (< 14°C veto -> T = 0), W = 1.0, P = 1.0 -> S = 80% >= 70%, yet veto forces RED
        WeatherHour hour = new WeatherHour(T1, 12.0, 1.0, 2.0, 0.0);

        HourlyWeatherScore score = scoringService.evaluateHour(SportType.TABLE_TENNIS, hour);

        assertThat(score.temperatureFactor()).isZero();
        assertThat(score.scorePercent()).isEqualTo(80.0);
        assertThat(score.hasCriticalVeto()).isTrue();
        assertThat(score.status()).isEqualTo(SuitabilityStatus.RED);
    }

    @Test
    void tableTennis_exactBoundaryValues_followAppendixAOperators() {
        // Optimum edges: 18C, 24C, wind 2.0, gusts 6.0 (not > 6.0), precip 0.0 -> GREEN 100%
        HourlyWeatherScore optLower = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(T1, 18.0, 2.0, 6.0, 0.0));
        HourlyWeatherScore optUpper = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(T1, 24.0, 2.0, 6.0, 0.0));
        assertThat(optLower.status()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(optLower.scorePercent()).isEqualTo(100.0);
        assertThat(optUpper.status()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(optUpper.scorePercent()).isEqualTo(100.0);

        // Temperature interpolation midpoint: 16C -> T = 0.5; S = (0.2*0.5 + 0.5 + 0.3)*100 = 90%
        HourlyWeatherScore midTemp = scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(T1, 16.0, 1.0, 2.0, 0.0));
        assertThat(midTemp.temperatureFactor()).isEqualTo(0.5);
        assertThat(midTemp.scorePercent()).isEqualTo(90.0);

        // Exact lower/upper veto thresholds: 14C -> T=0, wind 4.0 -> W=0, precip > 0 -> P=0
        assertThat(scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(T1, 14.0, 1.0, 2.0, 0.0)).status())
                .isEqualTo(SuitabilityStatus.RED);
        assertThat(scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(T1, 21.0, 4.0, 2.0, 0.0)).status())
                .isEqualTo(SuitabilityStatus.RED);
        assertThat(scoringService.evaluateHour(
                SportType.TABLE_TENNIS, new WeatherHour(T1, 21.0, 1.0, 2.0, 0.1)).status())
                .isEqualTo(SuitabilityStatus.RED);
    }

    @Test
    void miniFootball_exactBoundaryOperatorsAndLinearInterpolation() {
        // Precip 0.75 mm/h -> P = (1.5 - 0.75)/1.5 = 0.5 -> S = (0.3 + 0.2 + 0.5*0.5)*100 = 75% (GREEN)
        HourlyWeatherScore lightRain = scoringService.evaluateHour(
                SportType.MINI_FOOTBALL, new WeatherHour(T1, 18.0, 3.0, 12.0, 0.75));
        assertThat(lightRain.precipitationFactor()).isEqualTo(0.5);
        assertThat(lightRain.windFactor()).isEqualTo(1.0); // Gusts 12 m/s are NOT a veto for mini football
        assertThat(lightRain.scorePercent()).isEqualTo(75.0);
        assertThat(lightRain.status()).isEqualTo(SuitabilityStatus.GREEN);

        // Precip exactly 1.5 mm/h (>= 1.5 veto) -> P = 0 -> RED
        HourlyWeatherScore exactVetoRain = scoringService.evaluateHour(
                SportType.MINI_FOOTBALL, new WeatherHour(T1, 18.0, 3.0, 3.0, 1.5));
        assertThat(exactVetoRain.precipitationFactor()).isZero();
        assertThat(exactVetoRain.status()).isEqualTo(SuitabilityStatus.RED);

        // Wind 7.5 m/s -> W = (10 - 7.5)/5 = 0.5; Temp 8.5 -> T = (8.5 - 5)/7 = 0.5
        HourlyWeatherScore midValues = scoringService.evaluateHour(
                SportType.MINI_FOOTBALL, new WeatherHour(T1, 8.5, 7.5, 8.0, 0.0));
        assertThat(midValues.temperatureFactor()).isCloseTo(0.5, within(1e-6));
        assertThat(midValues.windFactor()).isCloseTo(0.5, within(1e-6));
    }

    @Test
    void basketball_exactBoundaryOperators() {
        // Optimum edges: 10C and 32C, wind 4.0, precip 0 -> GREEN 100%
        assertThat(scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(T1, 10.0, 4.0, 9.0, 0.0)).status())
                .isEqualTo(SuitabilityStatus.GREEN);
        assertThat(scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(T1, 32.0, 4.0, 9.0, 0.0)).status())
                .isEqualTo(SuitabilityStatus.GREEN);

        // Outside 10..32 -> T = 0 veto -> RED
        assertThat(scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(T1, 9.9, 2.0, 3.0, 0.0)).temperatureFactor())
                .isZero();
        assertThat(scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(T1, 32.1, 2.0, 3.0, 0.0)).temperatureFactor())
                .isZero();

        // Wind 5.5 m/s -> W = (7 - 5.5)/3 = 0.5 -> S = (0.3 + 0.3*0.5 + 0.4)*100 = 85% (GREEN)
        HourlyWeatherScore midWind = scoringService.evaluateHour(
                SportType.BASKETBALL, new WeatherHour(T1, 20.0, 5.5, 10.0, 0.0));
        assertThat(midWind.windFactor()).isEqualTo(0.5);
        assertThat(midWind.scorePercent()).isEqualTo(85.0);
        assertThat(midWind.status()).isEqualTo(SuitabilityStatus.GREEN);
    }

    @Test
    void missingSingleParameter_usesNeutral08FallbackAndNotesInExplanation() {
        // Missing temperature -> T = 0.8; W = 1.0, P = 1.0 -> S = (0.2*0.8 + 0.5 + 0.3)*100 = 96%
        WeatherHour hour = new WeatherHour(T1, null, 1.5, null, 0.0);

        IntervalWeatherScore result = scoringService.evaluateInterval(SportType.TABLE_TENNIS, List.of(hour));

        assertThat(result.hourlyBreakdown().get(0).temperatureFactor()).isEqualTo(0.8);
        assertThat(result.scorePercent()).isEqualTo(96.0);
        assertThat(result.status()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(result.fallbackNotes()).hasSize(1);
        assertThat(result.explanation()).contains("F=0.8");
    }

    @Test
    void evaluateInterval_neutralWeatherResult_preservesNeutralStatusWithoutFakeScore() {
        WeatherIntervalResult neutralApiResult = new WeatherIntervalResult(
                WeatherStatus.NEUTRAL,
                false,
                false,
                "Метеорологичната прогноза временно не е налична.",
                List.of()
        );

        IntervalWeatherScore score = scoringService.evaluateInterval(SportType.BASKETBALL, neutralApiResult);

        assertThat(score.status()).isEqualTo(SuitabilityStatus.NEUTRAL);
        assertThat(score.scorePercent()).isNull();
        assertThat(score.recommendIndoor()).isFalse();
        assertThat(score.explanation()).contains("временно не е налична");
    }
}