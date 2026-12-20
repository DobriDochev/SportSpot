import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest';

import {
  cleanup,
  fireEvent,
  render,
  screen,
} from '@testing-library/react';

import userEvent from '@testing-library/user-event';

import SearchPage from './SearchPage';
import { searchFacilities } from '../services/searchService';
import * as authSession from '../services/authSession';
import * as apiClient from '../services/api/client';

import type { SearchApiResponse } from '../types/searchApi';

vi.mock('../services/searchService', () => ({
  searchFacilities: vi.fn(),
}));

const validResponse: SearchApiResponse = {
  sport: 'TABLE_TENNIS',
  startAtUtc: '2026-12-21T16:00:00Z',
  endAtUtc: '2026-12-21T17:00:00Z',
  referenceLatitude: 42.6977,
  referenceLongitude: 23.3219,
  overallWeatherStatus: 'GREEN',
  lowestOutdoorScorePercent: 92,
  indoorAlternativesRecommended: false,
  weatherNotice: 'Благоприятни метеорологични условия.',
  results: [
    {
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
    },
  ],
  indoorAlternatives: [],
};

afterEach(() => {
  cleanup();
});

beforeEach(() => {
  vi.mocked(searchFacilities).mockReset();
  vi.mocked(searchFacilities).mockResolvedValue(validResponse);
});

function getTomorrowDateValue(): string {
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);

  const year = tomorrow.getFullYear();
  const month = String(tomorrow.getMonth() + 1).padStart(2, '0');
  const day = String(tomorrow.getDate()).padStart(2, '0');

  return `${year}-${month}-${day}`;
}

async function fillValidSearchForm() {
  const user = userEvent.setup();

  await user.selectOptions(
    screen.getByLabelText(/Спорт/),
    'TABLE_TENNIS',
  );

  fireEvent.change(screen.getByLabelText(/Дата/), {
    target: { value: getTomorrowDateValue() },
  });

  fireEvent.change(screen.getByLabelText(/Начален час/), {
    target: { value: '18:00' },
  });

  fireEvent.change(screen.getByLabelText(/Продължителност/), {
    target: { value: '60' },
  });

  return user;
}

describe('SearchPage', () => {
  it('books an available managed facility using the UTC interval returned by search', async () => {
    vi.mocked(searchFacilities).mockResolvedValueOnce({
      ...validResponse,
      results: [{ ...validResponse.results[0], managementType: 'MANAGED' }],
    });
    vi.spyOn(authSession, 'getAuthSession').mockReturnValue({
      account: { role: 'PLAYER' },
    } as NonNullable<ReturnType<typeof authSession.getAuthSession>>);
    const request = vi.spyOn(apiClient, 'apiRequest').mockResolvedValue({ status: 'PENDING' });

    render(<SearchPage />);
    const user = await fillValidSearchForm();
    await user.click(screen.getByRole('button', { name: /Потърси спортен терен/ }));
    await user.click(await screen.findByRole('button', { name: 'Резервирай' }));

    expect(request).toHaveBeenCalledWith('facilities/facility-1/bookings', {
      method: 'POST',
      body: JSON.stringify({
        startAt: '2026-12-21T16:00:00.000Z',
        endAt: '2026-12-21T17:00:00.000Z',
      }),
    });
    expect(await screen.findByText(/чака потвърждение/)).toBeInTheDocument();
  });

  it('renders the search form and initial results state', () => {
    render(<SearchPage />);

    expect(
      screen.getByRole('heading', {
        name: 'Какво искаш да спортуваш?',
      }),
    ).toBeInTheDocument();

    expect(screen.getByLabelText(/Спорт/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Дата/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Начален час/)).toBeInTheDocument();

    expect(
      screen.getByLabelText(/Продължителност/),
    ).toBeInTheDocument();

    expect(
      screen.getByText('Готов ли си за следващата игра?'),
    ).toBeInTheDocument();

    expect(searchFacilities).not.toHaveBeenCalled();
  });

  it('displays validation errors when submitting an empty form', async () => {
    const user = userEvent.setup();

    render(<SearchPage />);

    await user.click(
      screen.getByRole('button', {
        name: /Потърси спортен терен/,
      }),
    );

    expect(
      screen.getByText('Моля, избери спорт.'),
    ).toBeInTheDocument();

    expect(
      screen.getByText('Моля, избери дата.'),
    ).toBeInTheDocument();

    expect(
      screen.getByText('Моля, избери начален час.'),
    ).toBeInTheDocument();

    expect(
      screen.getByText('Моля, въведи продължителност.'),
    ).toBeInTheDocument();

    expect(searchFacilities).not.toHaveBeenCalled();
  });

  it('clears dependent validation errors when the date changes', async () => {
    const user = userEvent.setup();

    render(<SearchPage />);

    await user.click(
      screen.getByRole('button', {
        name: /Потърси спортен терен/,
      }),
    );

    fireEvent.change(screen.getByLabelText(/Дата/), {
      target: { value: getTomorrowDateValue() },
    });

    expect(
      screen.queryByText('Моля, избери дата.'),
    ).not.toBeInTheDocument();

    expect(
      screen.queryByText('Моля, избери начален час.'),
    ).not.toBeInTheDocument();

    expect(
      screen.queryByText('Моля, въведи продължителност.'),
    ).not.toBeInTheDocument();

    expect(
      screen.getByText('Моля, избери спорт.'),
    ).toBeInTheDocument();
  });

  it('sends a valid request and displays real search results', async () => {
  render(<SearchPage />);

  const user = userEvent.setup();
  const tomorrowDate = getTomorrowDateValue();

  await user.selectOptions(
    screen.getByLabelText(/Спорт/),
    'TABLE_TENNIS',
  );

  fireEvent.change(screen.getByLabelText(/Дата/), {
    target: { value: tomorrowDate },
  });

  fireEvent.change(screen.getByLabelText(/Начален час/), {
    target: { value: '18:00' },
  });

  fireEvent.change(screen.getByLabelText(/Продължителност/), {
    target: { value: '60' },
  });

  await user.click(
    screen.getByRole('button', {
      name: /Потърси спортен терен/,
    }),
  );

  expect(
    await screen.findByText('Тенис на маса Борисова градина'),
  ).toBeInTheDocument();

  expect(searchFacilities).toHaveBeenCalledTimes(1);

  expect(searchFacilities).toHaveBeenCalledWith({
    sport: 'TABLE_TENNIS',
    date: tomorrowDate,
    startTime: '18:00',
    durationMinutes: 60,
  });

  expect(
    screen.getByText(/Намерени обекти:/),
  ).toBeInTheDocument();

  expect(
    screen.getAllByText('Подходящи условия'),
  ).toHaveLength(2);
});

  it('shows an empty state when the API returns no facilities', async () => {
    vi.mocked(searchFacilities).mockResolvedValueOnce({
      ...validResponse,
      results: [],
      indoorAlternatives: [],
    });

    render(<SearchPage />);

    const user = await fillValidSearchForm();

    await user.click(
      screen.getByRole('button', {
        name: /Потърси спортен терен/,
      }),
    );

    expect(
      await screen.findByText('Няма намерени спортни обекти'),
    ).toBeInTheDocument();
  });

  it('shows an error and allows retrying the search', async () => {
    vi.mocked(searchFacilities).mockRejectedValueOnce(
      new Error('Network error'),
    );

    render(<SearchPage />);

    const user = await fillValidSearchForm();

    await user.click(
      screen.getByRole('button', {
        name: /Потърси спортен терен/,
      }),
    );

    expect(
      await screen.findByText(
        /Не успяхме да се свържем със сървъра/,
      ),
    ).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', {
        name: 'Опитай отново',
      }),
    );

    expect(
      await screen.findByText('Тенис на маса Борисова градина'),
    ).toBeInTheDocument();

    expect(searchFacilities).toHaveBeenCalledTimes(2);
  });

  it('resets all form values and results', async () => {
    render(<SearchPage />);

    const user = await fillValidSearchForm();

    await user.click(
      screen.getByRole('button', {
        name: /Потърси спортен терен/,
      }),
    );

    expect(
      await screen.findByText('Тенис на маса Борисова градина'),
    ).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', {
        name: 'Изчисти',
      }),
    );

    expect(screen.getByLabelText(/Спорт/)).toHaveValue('');
    expect(screen.getByLabelText(/Дата/)).toHaveValue('');
    expect(screen.getByLabelText(/Начален час/)).toHaveValue('');

    expect(
      screen.getByLabelText(/Продължителност/),
    ).toHaveValue(null);

    expect(
      screen.queryByText('Тенис на маса Борисова градина'),
    ).not.toBeInTheDocument();

    expect(
      screen.getByText('Готов ли си за следващата игра?'),
    ).toBeInTheDocument();
  });
});
