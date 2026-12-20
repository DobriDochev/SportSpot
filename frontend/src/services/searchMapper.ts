import type {
  SearchApiFacilityResult,
  SearchApiResponse,
} from '../types/searchApi';

import type {
  SearchAlternativeViewModel,
  SearchResultViewModel,
  SearchWeatherStatus,
  SearchWeatherSummaryViewModel,
} from '../types/search';

export interface MappedSearchResponse {
  results: SearchResultViewModel[];
  weatherSummary: SearchWeatherSummaryViewModel;
}

function mapWeatherStatus(
  status: SearchApiFacilityResult['weatherStatus'],
): SearchWeatherStatus {
  switch (status) {
    case 'GREEN':
      return 'favorable';
    case 'RED':
      return 'unfavorable';
    case 'NEUTRAL':
      return 'unknown';
  }
}

function getWeatherStatusLabel(
  status: SearchWeatherStatus,
): string {
  switch (status) {
    case 'favorable':
      return 'Подходящи условия';
    case 'unfavorable':
      return 'Неподходящи условия';
    case 'unknown':
      return 'Няма достатъчно данни';
  }
}

function getAvailabilityLabel(
  facility: SearchApiFacilityResult,
): string {
  if (facility.availabilityNote) {
    return facility.availabilityNote;
  }

  switch (facility.availabilityStatus) {
    case 'AVAILABLE':
      return 'Свободен за резервация';
    case 'UNAVAILABLE':
      return 'Недостъпен за избрания период';
    case 'COORDINATION_ONLY':
      return 'Необходима е предварителна координация';
  }
}

function getFacilityTypeLabel(indoor: boolean): string {
  return indoor ? 'Закрит' : 'Открит';
}

function getManagementTypeLabel(
  managementType: string | null,
): string {
  switch (managementType?.toUpperCase()) {
    case 'PUBLIC':
      return 'Обществен';
    case 'MANAGED':
      return 'Управляван';
    default:
      return 'Неуточнен тип управление';
  }
}

function formatDistance(distanceKm: number): string | null {
  if (!Number.isFinite(distanceKm) || distanceKm < 0) {
    return null;
  }

  if (distanceKm < 1) {
    return `${Math.round(distanceKm * 1000)} м`;
  }

  return `${distanceKm.toLocaleString('bg-BG', {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
  })} км`;
}

function mapFacility(
  facility: SearchApiFacilityResult,
): SearchResultViewModel {
  const weatherStatus = mapWeatherStatus(
    facility.weatherStatus,
  );

  return {
    facilityId: facility.facilityId,
    canBook: facility.managementType === 'MANAGED' &&
      facility.availabilityStatus === 'AVAILABLE' && facility.exclusiveReservationAvailable,
    name: facility.name,
    address: facility.address ?? '',
    facilityTypeLabel: getFacilityTypeLabel(facility.indoor),
    managementTypeLabel: getManagementTypeLabel(
      facility.managementType,
    ),
    distanceLabel: formatDistance(facility.distanceKm),
    availabilityLabel: getAvailabilityLabel(facility),
    weatherStatus,
    weatherStatusLabel: getWeatherStatusLabel(weatherStatus),
    weatherScore: facility.weatherScorePercent,
    weatherReason:
      facility.weatherExplanation ||
      (facility.riskFactors.length > 0
        ? facility.riskFactors.join(', ')
        : null),
  };
}

function mapIndoorAlternative(
  facility: SearchApiFacilityResult,
): SearchAlternativeViewModel {
  return {
    facilityId: facility.facilityId,
    name: facility.name,
    address: facility.address ?? '',
    availabilityLabel: getAvailabilityLabel(facility),
  };
}

export function mapSearchResponse(
  response: SearchApiResponse,
): MappedSearchResponse {
  const weatherStatus = mapWeatherStatus(
    response.overallWeatherStatus,
  );

  return {
    results: response.results.map(mapFacility),

    weatherSummary: {
      status: weatherStatus,
      score: response.lowestOutdoorScorePercent,
      notice: response.weatherNotice,
      indoorAlternativesRecommended:
        response.indoorAlternativesRecommended,
      indoorAlternatives:
        response.indoorAlternatives.map(mapIndoorAlternative),
    },
  };
}
