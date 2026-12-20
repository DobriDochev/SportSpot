
import {
  afterEach,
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
import { apiRequest } from '../services/api/client';

vi.mock('../services/api/client', () => ({
  apiRequest: vi.fn(),
  ApiError: class extends Error {},
}));

vi.mock('../services/authSession', () => ({
  getAuthSession: () => ({ account: { role: 'PLAYER' } }),
}));

afterEach(() => {
  cleanup();
});

function getTomorrowDateValue(): string {
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);

  const year = tomorrow.getFullYear();
  const month = String(tomorrow.getMonth() + 1).padStart(2, '0');
  const day = String(tomorrow.getDate()).padStart(2, '0');

  return `${year}-${month}-${day}`;
}

describe('SearchPage', () => {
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

  it('submits a booking for the selected search result and period', async () => {
    const user = userEvent.setup();
    const date = getTomorrowDateValue();
    vi.mocked(apiRequest).mockResolvedValueOnce([{
      id: 'court-1',
      name: 'Тестов корт',
      address: 'София',
      indoor: true,
      managementType: 'MANAGED',
      sports: [{ name: 'Тенис на маса' }],
    }]).mockResolvedValueOnce({ status: 'PENDING' });

    render(<SearchPage />);

    await user.selectOptions(
      screen.getByLabelText(/Спорт/),
      'TABLE_TENNIS',
    );

    fireEvent.change(screen.getByLabelText(/Дата/), {
      target: { value: date },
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

    await user.click(await screen.findByRole('button', { name: 'Тестов корт' }));
    await user.click(screen.getByRole('button', { name: 'Резервирай' }));

    expect(apiRequest).toHaveBeenCalledWith('facilities?sport=TABLE_TENNIS');
    expect(apiRequest).toHaveBeenCalledWith('facilities/court-1/bookings', {
      method: 'POST',
      body: JSON.stringify({
        startAt: new Date(`${date}T18:00`).toISOString(),
        endAt: new Date(`${date}T19:00`).toISOString(),
      }),
    });
    expect(await screen.findByText(/чака потвърждение/)).toBeInTheDocument();
  });

  it('resets all form values and validation errors', async () => {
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
      screen.queryByText('Моля, избери спорт.'),
    ).not.toBeInTheDocument();

    expect(
      screen.getByText('Готов ли си за следващата игра?'),
    ).toBeInTheDocument();
  });
});
