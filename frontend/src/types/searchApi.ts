export type SearchApiSport =
  | 'TABLE_TENNIS'
  | 'MINI_FOOTBALL'
  | 'BASKETBALL';

export type SearchApiWeatherStatus =
  | 'GREEN'
  | 'RED'
  | 'NEUTRAL';

export type SearchApiAvailabilityStatus =
  | 'AVAILABLE'
  | 'UNAVAILABLE'
  | 'COORDINATION_ONLY';

export interface SearchApiRequest {
  sport: SearchApiSport;
  date: string;
  startTime: string;
  durationMinutes: number;
}

export interface SearchApiFacilityResult {
  facilityId: string;
  name: string;
  address: string | null;
  latitude: number;
  longitude: number;
  indoor: boolean;
  managementType: string | null;
  surface: string | null;
  maintenanceStatus: string | null;
  distanceKm: number;
  matchesDistrict: boolean;
  availabilityStatus: SearchApiAvailabilityStatus;
  availableForInterval: boolean;
  coordinationOnly: boolean;
  exclusiveReservationAvailable: boolean;
  availabilityNote: string | null;
  weatherStatus: SearchApiWeatherStatus;
  weatherScorePercent: number | null;
  weatherSuitabilityProven: boolean;
  riskFactors: string[];
  weatherExplanation: string | null;
}

export interface SearchApiResponse {
  sport: SearchApiSport;
  startAtUtc: string;
  endAtUtc: string;
  referenceLatitude: number;
  referenceLongitude: number;
  overallWeatherStatus: SearchApiWeatherStatus;
  lowestOutdoorScorePercent: number | null;
  indoorAlternativesRecommended: boolean;
  weatherNotice: string | null;
  results: SearchApiFacilityResult[];
  indoorAlternatives: SearchApiFacilityResult[];
}