package sportspot.search.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import sportspot.catalog.entity.Facility;
import sportspot.common.exception.BusinessRuleException;

import java.util.List;
import java.util.Locale;

@Component
public class GeoLocationResolver {

    public static final Coordinates DEFAULT_SOFIA_CENTER = new Coordinates(42.6977, 23.3219);

    public Coordinates resolveReferencePoint(
            List<Facility> facilities,
            String district,
            Double latitude,
            Double longitude
    ) {
        if ((latitude == null) != (longitude == null)) {
            throw new BusinessRuleException(
                    "INVALID_COORDINATES",
                    "Географската ширина и дължина трябва да се подават заедно",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (latitude != null) {
            if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0
                    || !Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
                throw new BusinessRuleException(
                        "INVALID_COORDINATES",
                        "Невалидни географски координати",
                        HttpStatus.BAD_REQUEST
                );
            }
            return new Coordinates(latitude, longitude);
        }

        if (district != null && !district.isBlank() && facilities != null) {
            List<Facility> matched = facilities.stream()
                    .filter(f -> matchesDistrict(f, district))
                    .toList();
            if (!matched.isEmpty()) {
                double avgLat = matched.stream().mapToDouble(Facility::getLatitude).average().orElseThrow();
                double avgLon = matched.stream().mapToDouble(Facility::getLongitude).average().orElseThrow();
                return new Coordinates(avgLat, avgLon);
            }
        }

        return DEFAULT_SOFIA_CENTER;
    }

    public boolean matchesDistrict(Facility facility, String district) {
        if (district == null || district.isBlank() || facility == null) {
            return false;
        }
        String query = district.trim().toLowerCase(Locale.ROOT);
        return containsIgnoreCase(facility.getAddress(), query)
                || containsIgnoreCase(facility.getName(), query);
    }

    public double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        final double earthRadiusKm = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(earthRadiusKm * c * 100.0) / 100.0;
    }

    private static boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    public record Coordinates(double latitude, double longitude) {
    }
}