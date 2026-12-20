package sportspot.search.dto;

import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;

import java.time.Instant;
import java.util.List;

public record SearchResponse(
        SportType sport,
        Instant startAtUtc,
        Instant endAtUtc,
        double referenceLatitude,
        double referenceLongitude,
        SuitabilityStatus overallWeatherStatus,
        Double lowestOutdoorScorePercent,
        boolean indoorAlternativesRecommended,
        String weatherNotice,
        List<SearchFacilityResult> results,
        List<SearchFacilityResult> indoorAlternatives
) {
    public SearchResponse {
        results = results == null ? List.of() : List.copyOf(results);
        indoorAlternatives = indoorAlternatives == null ? List.of() : List.copyOf(indoorAlternatives);
    }
}