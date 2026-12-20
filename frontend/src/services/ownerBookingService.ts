import { apiRequest } from './api/client';

import type { FacilitySummary } from '../types/facility';

import type {
  BookingDecision,
  CreateExternalBookingRequest,
  ExternalBookingResponse,
  OwnerBookingDecisionResponse,
  OwnerPendingBooking,
  FacilityCalendarResponse,
} from '../types/booking';

/**
 * Returns the facilities managed by the authenticated owner.
 */
export function getOwnerFacilities(): Promise<FacilitySummary[]> {
  return apiRequest<FacilitySummary[]>('owner/facilities');
}

/**
 * Returns all active pending booking requests for the owner's facilities.
 */
export function getPendingBookings(): Promise<OwnerPendingBooking[]> {
  return apiRequest<OwnerPendingBooking[]>('owner/bookings/pending');
}

/**
 * Confirms or rejects a player's booking request.
 */
export function decideBooking(
  bookingId: string,
  decision: BookingDecision,
): Promise<OwnerBookingDecisionResponse> {
  return apiRequest<OwnerBookingDecisionResponse>(
    `owner/bookings/${encodeURIComponent(bookingId)}`,
    {
      method: 'PATCH',
      body: JSON.stringify({ decision }),
    },
  );
}

/**
 * Creates an external reservation as an active calendar block.
 */
export function createExternalBooking(
  facilityId: string,
  request: CreateExternalBookingRequest,
): Promise<ExternalBookingResponse> {
  return apiRequest<ExternalBookingResponse>(
    `owner/facilities/${encodeURIComponent(facilityId)}/blocks`,
    {
      method: 'POST',
      body: JSON.stringify(request),
    },
  );
}
/**
 * Returns occupied and free intervals for one facility and time range.
 */
export function getFacilityCalendar(
  facilityId: string,
  from: string,
  to: string,
): Promise<FacilityCalendarResponse> {
  const params = new URLSearchParams({ from, to });

  return apiRequest<FacilityCalendarResponse>(
    `facilities/${encodeURIComponent(facilityId)}/calendar?${params.toString()}`,
  );
}