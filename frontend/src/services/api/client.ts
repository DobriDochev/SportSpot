import { getAuthSession } from '../authSession';

import type { ApiErrorResponse } from '../../types/auth';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ||
  (import.meta.env.DEV ? 'http://localhost:8080/api/v1' : undefined);

if (!API_BASE_URL) {
  throw new Error(
    'VITE_API_BASE_URL is not configured. Please check your .env file.',
  );
}

export class ApiError extends Error {
  public readonly status: number;
  public readonly code: string;
  public readonly details: unknown;

  constructor(
    status: number,
    code: string,
    message: string,
    details: unknown = null,
  ) {
    super(message);

    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.details = details;
  }
}
function isApiErrorResponse(
  value: unknown,
): value is ApiErrorResponse {
  if (!value || typeof value !== 'object') {
    return false;
  }

  const error = value as Partial<ApiErrorResponse>;

  return (
    typeof error.status === 'number' &&
    typeof error.code === 'string' &&
    typeof error.message === 'string'
  );
}

export async function apiRequest<T>(
  path: string,
  { authenticated = true, ...options }: RequestInit & { authenticated?: boolean } = {},
): Promise<T> {
  const headers = new Headers(options.headers);

  headers.set('Accept', 'application/json');

  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  // Добавяме JWT токена, когато има активна сесия.
  const session = authenticated ? getAuthSession() : null;

  if (session) {
    headers.set(
      'Authorization',
      `${session.tokenType} ${session.accessToken}`,
    );
  }

  const response = await fetch(
    `${API_BASE_URL.replace(/\/$/, '')}/${path.replace(/^\//, '')}`,
    {
      ...options,
      headers,
    },
  );

  const responseText = await response.text();

  let responseBody: unknown = null;

  if (responseText) {
    try {
      responseBody = JSON.parse(responseText);
    } catch {
      if (response.ok) {
        throw new ApiError(
          response.status,
          'INVALID_RESPONSE',
          'Backend върна невалиден отговор.',
        );
      }
    }
  }

  if (!response.ok) {
    if (isApiErrorResponse(responseBody)) {
      throw new ApiError(
        responseBody.status,
        responseBody.code,
        responseBody.message,
        responseBody.details,
      );
    }

    throw new ApiError(
      response.status,
      'REQUEST_FAILED',
      'Заявката не беше успешна. Опитай отново.',
    );
  }

  if (response.status === 204 || responseBody === null) {
    return undefined as T;
  }

  return responseBody as T;
}
