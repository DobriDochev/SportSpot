import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import AdminDashboardPage from './AdminDashboardPage';
import {
  getAdminReportById,
  getAdminReports,
  updateReportedFacility,
} from '../services/reportService';

import type { OpeningHoursByDay } from '../types/facility';
import type { DataReportDetail } from '../types/reports';

vi.mock('../services/api/client', () => ({
  ApiError: class ApiError extends Error {},
}));
vi.mock('../services/reportService', () => ({
  getAdminReports: vi.fn(),
  getAdminReportById: vi.fn(),
  reviewAdminReport: vi.fn(),
  updateReportedFacility: vi.fn(),
}));

const weekdays: OpeningHoursByDay = {
  MONDAY: '07:00-22:00',
  TUESDAY: '07:00-22:00',
  WEDNESDAY: '07:00-22:00',
  THURSDAY: '07:00-22:00',
  FRIDAY: '07:00-22:00',
  SATURDAY: '07:00-22:00',
  SUNDAY: 'CLOSED',
};

const report: DataReportDetail = {
  id: 'report-1',
  facilityId: 'facility-1',
  facilityName: 'Зала Триадица',
  facilityManagementType: 'MANAGED',
  currentMaintenanceStatus: 'ACTIVE',
  currentOpeningHours: 'MONDAY: 07:00-22:00; SUNDAY: CLOSED',
  currentOpeningHoursByDay: weekdays,
  reporterId: 'player-1',
  reporterDisplayName: 'Иван',
  category: 'Друго',
  description: 'Счупен кош',
  targetField: null,
  proposedValue: null,
  status: 'OPEN',
  rejectionReason: null,
  reviewedById: null,
  reviewedByDisplayName: null,
  reviewedAt: null,
  createdAt: '2026-12-20T10:00:00Z',
};

async function openReport() {
  render(<AdminDashboardPage />);
  await userEvent.click(
    await screen.findByRole('button', { name: /Зала Триадица/ }),
  );
  return screen.findByLabelText('Понеделник, отваря в');
}

beforeEach(() => {
  vi.mocked(updateReportedFacility).mockReset();
  vi.mocked(getAdminReports).mockResolvedValue([report]);
  vi.mocked(getAdminReportById).mockResolvedValue(report);
});

afterEach(cleanup);

describe('Facility update from a report', () => {
  it('saves both the opening hours and the maintenance status', async () => {
    vi.mocked(updateReportedFacility).mockResolvedValue({
      ...report,
      currentOpeningHoursByDay: { ...weekdays, MONDAY: '09:00-22:00' },
      currentMaintenanceStatus: 'UNDER_MAINTENANCE',
    });
    const hours = await openReport();

    expect(hours).toHaveValue('07:00');
    expect(screen.getByLabelText('Неделя')).not.toBeChecked();
    fireEvent.change(hours, { target: { value: '09:00' } });
    await userEvent.selectOptions(
      screen.getByLabelText('Състояние на поддръжка'),
      'UNDER_MAINTENANCE',
    );
    await userEvent.click(
      screen.getByRole('button', { name: 'Запази промените' }),
    );

    expect(
      await screen.findByText('Данните за обекта са обновени.'),
    ).toBeInTheDocument();
    expect(updateReportedFacility).toHaveBeenCalledWith('report-1', {
      openingHoursByDay: { ...weekdays, MONDAY: '09:00-22:00' },
      maintenanceStatus: 'UNDER_MAINTENANCE',
    });
    expect(hours).toHaveValue('09:00');
  });

  it('sends only the changed field', async () => {
    vi.mocked(updateReportedFacility).mockResolvedValue(report);
    await openReport();

    const save = screen.getByRole('button', { name: 'Запази промените' });
    expect(save).toBeDisabled();
    await userEvent.selectOptions(
      screen.getByLabelText('Състояние на поддръжка'),
      'UNDER_MAINTENANCE',
    );
    await userEvent.click(save);

    expect(updateReportedFacility).toHaveBeenCalledWith('report-1', {
      maintenanceStatus: 'UNDER_MAINTENANCE',
    });
  });

  it('stays available after the report has been reviewed', async () => {
    vi.mocked(getAdminReportById).mockResolvedValue({
      ...report,
      status: 'APPROVED',
    });

    expect(await openReport()).toBeEnabled();
  });

  it('keeps the edit when saving fails', async () => {
    vi.mocked(updateReportedFacility).mockRejectedValue(new Error('offline'));
    const hours = await openReport();

    fireEvent.change(hours, { target: { value: '10:30' } });
    await userEvent.click(
      screen.getByRole('button', { name: 'Запази промените' }),
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Данните за обекта не можаха да бъдат обновени.',
    );
    expect(hours).toHaveValue('10:30');
  });

  it.each(['', '23:00'])('rejects the opening time "%s"', async (time) => {
    const hours = await openReport();

    fireEvent.change(hours, { target: { value: time } });
    await userEvent.click(
      screen.getByRole('button', { name: 'Запази промените' }),
    );

    expect(screen.getByRole('alert')).toHaveTextContent('Понеделник:');
    expect(updateReportedFacility).not.toHaveBeenCalled();
  });

  it('copies Monday to every day', async () => {
    vi.mocked(updateReportedFacility).mockResolvedValue(report);
    await openReport();

    await userEvent.click(
      screen.getByRole('button', { name: 'Копирай понеделник за всички дни' }),
    );
    await userEvent.click(
      screen.getByRole('button', { name: 'Запази промените' }),
    );

    expect(updateReportedFacility).toHaveBeenCalledWith('report-1', {
      openingHoursByDay: { ...weekdays, SUNDAY: '07:00-22:00' },
    });
  });
});
