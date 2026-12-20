import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest';

import { cleanup, render, screen } from '@testing-library/react';

import type { UserRole } from './types/auth';

vi.mock('./services/api/client', () => ({
  ApiError: class ApiError extends Error {},
  apiRequest: vi.fn(),
}));

vi.mock('./services/reportService', () => ({
  getAdminReports: vi.fn().mockResolvedValue([]),
  getAdminReportById: vi.fn(),
  reviewAdminReport: vi.fn(),
}));

import App from './App';

function storeSession(role: UserRole) {
  window.sessionStorage.setItem(
    'sportspot.auth-session',
    JSON.stringify({
      accessToken: 'test-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
      expiresAt: Date.now() + 3_600_000,
      account: {
        id: 'user-1',
        email: 'user@example.com',
        displayName: 'Test User',
        role,
      },
    }),
  );
}

beforeEach(() => {
  window.sessionStorage.clear();
  window.history.pushState({}, '', '/admin');
});

afterEach(() => {
  cleanup();
});

describe('Admin route protection', () => {
  it.each<UserRole>(['PLAYER', 'OWNER'])(
    'redirects a %s away from /admin',
    async (role) => {
      storeSession(role);

      render(<App />);

      await vi.waitFor(() => expect(window.location.pathname).toBe('/'));
      expect(
        screen.queryByRole('heading', { name: 'Сигнали за неточности' }),
      ).not.toBeInTheDocument();
    },
  );

  it('redirects an anonymous visitor to the login page', async () => {
    render(<App />);

    await vi.waitFor(() => expect(window.location.pathname).toBe('/login'));
  });

  it('shows the reports panel to an admin', async () => {
    storeSession('ADMIN');

    render(<App />);

    expect(
      await screen.findByRole('heading', { name: 'Сигнали за неточности' }),
    ).toBeInTheDocument();
  });
});
