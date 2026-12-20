import { apiRequest } from './api/client';

import type {
  SearchApiRequest,
  SearchApiResponse,
} from '../types/searchApi';

/**
 * Изпраща критерии за търсене и връща подходящите спортни обекти.
 * Endpoint: POST /api/v1/search
 */
export function searchFacilities(
  request: SearchApiRequest,
): Promise<SearchApiResponse> {
  return apiRequest<SearchApiResponse>('search', {
    authenticated: false,
    method: 'POST',
    body: JSON.stringify(request),
  });
}
