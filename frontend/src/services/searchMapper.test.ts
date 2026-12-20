import { describe, expect, it } from 'vitest';

import { mapSearchResponse } from './searchMapper';

import type {
  SearchApiFacilityResult,
  SearchApiResponse,
} from '../types/searchApi';

const outdoorFacility: SearchApiFacilityResult = {
  facilityId: 'facility-1',
  name: 'Тенис на маса Борисова градина',
  address: 'София, Борисова градина',
  latitude: 42.687,
  longitude: 23.334,
  indoor: false,
  managementType: 'PUBLIC',
  surface: 'ASPHALT',
  maintenanceStatus: 'ACTIVE',
  distanceKm: 0.75,
  matchesDistrict: true,
  availabilityStatus: 'AVAILABLE',
  availableForInterval: true,
  coordinationOnly: false,
  exclusiveReservationAvailable: true,
  availabilityNote: 'Свободен слот за резервация',
  weatherStatus: 'GREEN',
  weatherScorePercent: 92,
  weatherSuitabilityProven: true,
  riskFactors: [],
  weatherExplanation: 'Благоприятни условия за игра.',
};

const indoorFacility: SearchApiFacilityResult = {
  ...outdoorFacility,
  facilityId: 'facility-2',
  name: 'Закрита спортна зала',
  address: 'София, център',
  indoor: true,
  managementType: 'MANAGED',
  distanceKm: 2.4,
  availabilityStatus: 'COORDINATION_ONLY',
  availableForInterval: true,
  coordinationOnly: true,
  exclusiveReservationAvailable: false,
  availabilityNote: 'Необходима е предварителна координация',
  weatherStatus: 'NEUTRAL',
  weatherScorePercent: null,
  weatherSuitabilityProven: false,
  riskFactors: ['Липсва прогноза'],
  weatherExplanation: 'Няма достатъчно метеорологични данни.',
};

const validResponse: SearchApiResponse = {
  sport: 'TABLE_TENNIS',
  startAtUtc: '2026-12-21T16:00:00Z',
  endAtUtc: '2026-12-21T17:00:00Z',
  referenceLatitude: 42.687,
  referenceLongitude: 23.334,
  overallWeatherStatus: 'GREEN',
  lowestOutdoorScorePercent: 92,
  indoorAlternativesRecommended: false,
  weatherNotice: 'Благоприятни метеорологични условия.',
  results: [outdoorFacility],
  indoorAlternatives: [],
};

describe('mapSearchResponse', () => {
  it('maps facility information and labels correctly', () => {
    const mapped = mapSearchResponse(validResponse);

    expect(mapped.results).toHaveLength(1);
    expect(mapped.results[0]).toEqual({
      facilityId: 'facility-1',
      canBook: false,
      name: 'Тенис на маса Борисова градина',
      address: 'София, Борисова градина',
      facilityTypeLabel: 'Открит',
      managementTypeLabel: 'Обществен',
      distanceLabel: '750 м',
      availabilityLabel: 'Свободен слот за резервация',
      weatherStatus: 'favorable',
      weatherStatusLabel: 'Подходящи условия',
      weatherScore: 92,
      weatherReason: 'Благоприятни условия за игра.',
    });
  });

  it('maps the general weather summary', () => {
    const mapped = mapSearchResponse(validResponse);

    expect(mapped.weatherSummary).toEqual({
      status: 'favorable',
      score: 92,
      notice: 'Благоприятни метеорологични условия.',
      indoorAlternativesRecommended: false,
      indoorAlternatives: [],
    });
  });

  it('maps indoor alternatives separately from search results', () => {
    const response: SearchApiResponse = {
      ...validResponse,
      overallWeatherStatus: 'RED',
      indoorAlternativesRecommended: true,
      results: [outdoorFacility],
      indoorAlternatives: [indoorFacility],
    };

    const mapped = mapSearchResponse(response);

    expect(mapped.results).toHaveLength(1);

    expect(mapped.weatherSummary.status).toBe('unfavorable');
    expect(
      mapped.weatherSummary.indoorAlternativesRecommended,
    ).toBe(true);

    expect(mapped.weatherSummary.indoorAlternatives).toEqual([
      {
        facilityId: 'facility-2',
        name: 'Закрита спортна зала',
        address: 'София, център',
        availabilityLabel:
          'Необходима е предварителна координация',
      },
    ]);
  });

  it('maps neutral weather and missing scores', () => {
    const response: SearchApiResponse = {
      ...validResponse,
      overallWeatherStatus: 'NEUTRAL',
      lowestOutdoorScorePercent: null,
      weatherNotice: 'Прогнозата временно не е налична.',
      results: [indoorFacility],
    };

    const mapped = mapSearchResponse(response);

    expect(mapped.results[0].weatherStatus).toBe('unknown');
    expect(mapped.results[0].weatherStatusLabel).toBe(
      'Няма достатъчно данни',
    );
    expect(mapped.results[0].weatherScore).toBeNull();

    expect(mapped.weatherSummary.status).toBe('unknown');
    expect(mapped.weatherSummary.score).toBeNull();
  });

  it('uses fallback availability labels when no note is provided', () => {
    const response: SearchApiResponse = {
      ...validResponse,
      results: [
        {
          ...outdoorFacility,
          availabilityNote: null,
        },
      ],
    };

    const mapped = mapSearchResponse(response);

    expect(mapped.results[0].availabilityLabel).toBe(
      'Свободен за резервация',
    );
  });

  it('handles an empty response', () => {
    const response: SearchApiResponse = {
      ...validResponse,
      results: [],
      indoorAlternatives: [],
    };

    const mapped = mapSearchResponse(response);

    expect(mapped.results).toEqual([]);
    expect(mapped.weatherSummary.indoorAlternatives).toEqual([]);
  });
});
