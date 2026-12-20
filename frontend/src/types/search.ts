export type SearchWeatherStatus =
  | 'favorable'
  | 'unfavorable'
  | 'unknown';

export type SearchResultsState =
  | 'idle'
  | 'loading'
  | 'success'
  | 'empty'
  | 'error';

export interface SearchAlternativeViewModel {
  facilityId: string;
  name: string;
  address: string;
  availabilityLabel: string;
}

export interface SearchResultViewModel {
  facilityId: string;
  canBook: boolean;
  name: string;
  address: string;

  facilityTypeLabel: string;
  managementTypeLabel: string;

  distanceLabel: string | null;
  availabilityLabel: string;

  weatherStatus: SearchWeatherStatus;
  weatherStatusLabel: string;
  weatherScore: number | null;
  weatherReason: string | null;
}

export interface SearchWeatherSummaryViewModel {
  status: SearchWeatherStatus;
  score: number | null;
  notice: string | null;
  indoorAlternativesRecommended: boolean;
  indoorAlternatives: SearchAlternativeViewModel[];
}
