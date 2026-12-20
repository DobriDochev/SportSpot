
import { apiRequest } from './api/client';

import type {
  FacilityDetail,
  FacilityFilters,
  FacilitySummary,
} from '../types/facility';

/**
 * Retrieves the list of active facilities.
 * Optional filters can be applied by sport and facility type.
 */
export async function getFacilities(
  filters: FacilityFilters = {},
): Promise<FacilitySummary[]> {
  const params = new URLSearchParams();

  if (filters.sport) {
    params.set('sport', filters.sport);
  }

  if (filters.indoor !== undefined && filters.indoor !== null) {
    params.set('indoor', String(filters.indoor));
  }

  const query = params.toString();
  const endpoint = query ? `facilities?${query}` : 'facilities';

  return apiRequest<FacilitySummary[]>(endpoint, { authenticated: false });
}

/**
 * Retrieves detailed information about one facility.
 */
export async function getFacilityById(
  id: string,
): Promise<FacilityDetail> {
  return apiRequest<FacilityDetail>(
    `facilities/${encodeURIComponent(id)}`,
    { authenticated: false },
  );
}
