import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import ComplaintPage from './ComplaintPage';
import { ApiError } from '../services/api/client';
import { getFacilities } from '../services/facilityService';
import { createReport } from '../services/reportService';

import type { FacilitySummary } from '../types/facility';
import type { DataReportDetail } from '../types/reports';

vi.mock('../services/api/client', () => ({
  ApiError: class ApiError extends Error {
    public readonly status: number;

    constructor(status: number, _code: string, message: string) {
      super(message);
      this.status = status;
    }
  },
}));
vi.mock('../services/facilityService', () => ({ getFacilities: vi.fn() }));
vi.mock('../services/reportService', () => ({ createReport: vi.fn() }));

function facility(
  id: string,
  managementType: FacilitySummary['managementType'],
): FacilitySummary {
  return {
    id,
    name: `Обект ${id}`,
    address: 'София',
    latitude: 42.69,
    longitude: 23.32,
    indoor: false,
    managementType,
    maintenanceStatus: 'ACTIVE',
    sports: [],
  };
}

async function fillAndSubmit() {
  const user = userEvent.setup();
  await user.selectOptions(
    await screen.findByLabelText('Спортен обект'),
    'public-1',
  );
  await user.selectOptions(screen.getByLabelText('Категория'), 'Друго');
  await user.type(screen.getByLabelText('Описание'), '  Счупен кош  ');
  await user.click(screen.getByRole('button', { name: 'Изпрати сигнала' }));
}

beforeEach(() => {
  vi.mocked(createReport).mockReset();
  vi.mocked(getFacilities)
    .mockReset()
    .mockResolvedValue([
      facility('public-1', 'PUBLIC'),
      facility('managed-1', 'MANAGED'),
    ]);
});

afterEach(cleanup);

describe('ComplaintPage', () => {
  it('offers both public and managed facilities', async () => {
    render(<ComplaintPage />);

    expect(
      await screen.findByRole('option', { name: 'Обект public-1' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('option', { name: 'Обект managed-1' }),
    ).toBeInTheDocument();
  });

  it('requires every field', async () => {
    render(<ComplaintPage />);

    await userEvent.click(
      await screen.findByRole('button', { name: 'Изпрати сигнала' }),
    );

    expect(screen.getByText('Моля, избери спортен обект.')).toBeInTheDocument();
    expect(screen.getByText('Моля, избери категория.')).toBeInTheDocument();
    expect(screen.getByText('Моля, опиши проблема.')).toBeInTheDocument();
    expect(createReport).not.toHaveBeenCalled();
  });

  it('submits the complaint and clears the form', async () => {
    vi.mocked(createReport).mockResolvedValue({} as DataReportDetail);
    render(<ComplaintPage />);

    await fillAndSubmit();

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Сигналът е изпратен успешно',
    );
    expect(createReport).toHaveBeenCalledWith('public-1', {
      category: 'Друго',
      description: 'Счупен кош',
    });
    expect(screen.getByLabelText('Описание')).toHaveValue('');
  });

  it('shows the server error and keeps the entered text', async () => {
    vi.mocked(createReport).mockRejectedValue(
      new ApiError(400, 'VALIDATION_ERROR', 'Невалиден сигнал'),
    );
    render(<ComplaintPage />);

    await fillAndSubmit();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Невалиден сигнал',
    );
    expect(screen.getByLabelText('Описание')).toHaveValue('  Счупен кош  ');
  });
});
