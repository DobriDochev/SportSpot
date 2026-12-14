import { apiRequest } from './api/client';

import type {
  Account,
  LoginRequest,
  LoginResponse,
  RegisterRequest,
} from '../types/auth';

/**
 * Регистрира нов Player профил.
 */
export function registerAccount(
  request: RegisterRequest,
): Promise<Account> {
  return apiRequest<Account>('auth/register', {
    method: 'POST',
    body: JSON.stringify(request),
  });
}

/**
 * Влиза в съществуващ потребителски профил.
 */
export function loginAccount(
  request: LoginRequest,
): Promise<LoginResponse> {
  return apiRequest<LoginResponse>('auth/login', {
    method: 'POST',
    body: JSON.stringify(request),
  });
}