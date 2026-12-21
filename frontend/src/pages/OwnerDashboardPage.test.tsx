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

import { ApiError } from '../services/api/client';

import {
  createExternalBooking,
  decideBooking,
  getFacilityCalendar,
  getOwnerFacilities,
  getPendingBookings,
} from '../services/ownerBookingService';

import OwnerDashboardPage from './OwnerDashboardPage';

import type { FacilitySummary } from '../types/facility';
import type {
  FacilityCalendarResponse,
  OwnerPendingBooking,
} from '../types/booking';

vi.mock('../services/ownerBookingService', () => ({
  createExternalBooking: vi.fn(),
  decideBooking: vi.fn(),
  getFacilityCalendar: vi.fn(),
  getOwnerFacilities: vi.fn(),
  getPendingBookings: vi.fn(),
}));

const facility: FacilitySummary = {
  id: 'facility-1',
  name: 'Зала Център',
  address: 'Видин',
  latitude: 43.9962,
  longitude: 22.8679,
  indoor: true,
  managementType: 'MANAGED',
  maintenanceStatus: 'ACTIVE',
  sports: [
    {
      id: 'sport-1',
      code: 'TABLE_TENNIS',
      name: 'Тенис на маса',
    },
  ],
};

const pendingBooking: OwnerPendingBooking = {
  id: 'booking-1',
  facilityId: 'facility-1',
  createdBy: 'player-1',
  startAt: '2030-01-02T16:00:00Z',
  endAt: '2030-01-02T17:00:00Z',
  externalReference: null,
  kind: 'BOOKING',
  status: 'PENDING',
  expiresAt: '2030-01-02T15:00:00Z',
};

const calendar: FacilityCalendarResponse = {
  facilityId: 'facility-1',
  openingHours: '08:00-22:00',
  from: '2030-01-02T00:00:00Z',
  to: '2030-01-03T00:00:00Z',
  busySlots: [
    {
      startAt: '2030-01-02T16:00:00Z',
      endAt: '2030-01-02T17:00:00Z',
      kind: 'BOOKING',
      status: 'CONFIRMED',
    },
  ],
  freeSlots: [
    {
      startAt: '2030-01-02T17:00:00Z',
      endAt: '2030-01-02T18:00:00Z',
      durationMinutes: 60,
    },
  ],
};

function renderOwnerPage() {
  const user = userEvent.setup();
  render(<OwnerDashboardPage />);
  return user;
}

async function fillExternalBookingForm() {
  fireEvent.change(screen.getByLabelText('Дата *'), {
    target: { value: '02/01/2030' },
  });

  fireEvent.change(screen.getByLabelText('Начален час *'), {
    target: { value: '10:00' },
  });

  fireEvent.change(screen.getByLabelText('Краен час *'), {
    target: { value: '11:00' },
  });

  fireEvent.change(screen.getByLabelText('Бележка или външен номер'), {
    target: { value: 'Резервация по телефон' },
  });
}

beforeEach(() => {
  vi.mocked(getOwnerFacilities)
    .mockReset()
    .mockResolvedValue([facility]);

  vi.mocked(getPendingBookings)
    .mockReset()
    .mockResolvedValue([pendingBooking]);

  vi.mocked(getFacilityCalendar)
    .mockReset()
    .mockResolvedValue(calendar);

  vi.mocked(decideBooking)
    .mockReset()
    .mockImplementation(async (bookingId, decision) => ({
      bookingId,
      status: decision,
    }));

  vi.mocked(createExternalBooking)
    .mockReset()
    .mockResolvedValue({
      blockId: 'block-1',
      facilityId: 'facility-1',
      startAt: '2030-01-02T08:00:00Z',
      endAt: '2030-01-02T09:00:00Z',
      status: 'ACTIVE',
      externalReference: 'Резервация по телефон',
    });
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('OwnerDashboardPage', () => {
  it('loads the owner facilities, pending bookings and calendar', async () => {
    renderOwnerPage();

    expect(
      await screen.findByRole('heading', {
        name: 'Чакащи резервации',
      }),
    ).toBeInTheDocument();

    expect(
      screen.getByRole('heading', { name: 'Зала Център' }),
    ).toBeInTheDocument();

    expect(
      screen.getByText('Номер на заявка: booking-'),
    ).toBeInTheDocument();

    expect(getOwnerFacilities).toHaveBeenCalledTimes(1);
    expect(getPendingBookings).toHaveBeenCalledTimes(1);

    expect(
      await screen.findByText('Заети интервали'),
    ).toBeInTheDocument();

    expect(
      screen.getByText('Свободни часове'),
    ).toBeInTheDocument();

    expect(
      screen.getByText('Външна резервация'),
    ).toBeInTheDocument();
  });

  it('confirms a player booking and removes it from pending requests', async () => {
    const user = renderOwnerPage();

    await user.click(
      await screen.findByRole('button', { name: 'Приеми' }),
    );

    expect(decideBooking).toHaveBeenCalledWith(
      'booking-1',
      'CONFIRMED',
    );

    expect(
      await screen.findByText('Резервацията беше приета успешно.'),
    ).toBeInTheDocument();

    expect(
      await screen.findByText('Няма чакащи заявки'),
    ).toBeInTheDocument();
  });

  it('rejects a player booking after confirmation', async () => {
    const confirmSpy = vi
      .spyOn(window, 'confirm')
      .mockReturnValue(true);

    const user = renderOwnerPage();

    await user.click(
      await screen.findByRole('button', { name: 'Отхвърли' }),
    );

    expect(confirmSpy).toHaveBeenCalledTimes(1);

    expect(decideBooking).toHaveBeenCalledWith(
      'booking-1',
      'REJECTED',
    );

    expect(
      await screen.findByText('Резервацията беше отхвърлена.'),
    ).toBeInTheDocument();
  });

  it('creates an external reservation with the selected date and time', async () => {
    const user = renderOwnerPage();

    expect(
      await screen.findByRole('option', { name: /Зала Център/ }),
    ).toBeInTheDocument();

    await fillExternalBookingForm();

    await user.click(
      screen.getByRole('button', { name: 'Добави резервация' }),
    );

    const expectedStart = new Date(2030, 0, 2, 10, 0).toISOString();
    const expectedEnd = new Date(2030, 0, 2, 11, 0).toISOString();

    expect(createExternalBooking).toHaveBeenCalledWith(
      'facility-1',
      {
        startAt: expectedStart,
        endAt: expectedEnd,
        externalReference: 'Резервация по телефон',
      },
    );

    expect(
      await screen.findByText(
        /Външната резервация беше добавена успешно/,
      ),
    ).toBeInTheDocument();
  });

  it('shows a clear conflict message when the selected interval is occupied', async () => {
    vi.mocked(createExternalBooking).mockRejectedValueOnce(
      new ApiError(
        409,
        'CALENDAR_OVERLAP',
        'The interval overlaps an active calendar entry',
      ),
    );

    const user = renderOwnerPage();

    await screen.findByRole('option', { name: /Зала Център/ });

    await fillExternalBookingForm();

    await user.click(
      screen.getByRole('button', { name: 'Добави резервация' }),
    );

    expect(
      await screen.findByText(
        /Този часови интервал вече е зает/,
      ),
    ).toBeInTheDocument();
  });
});