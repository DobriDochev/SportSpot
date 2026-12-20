export type BookingDecision = 'CONFIRMED' | 'REJECTED';

export interface OwnerPendingBooking {
  id: string;
  facilityId: string;
  createdBy: string | null;
  startAt: string;
  endAt: string;
  externalReference: string | null;
  kind: string;
  status: string;
  expiresAt: string | null;
}

export interface OwnerBookingDecisionResponse {
  bookingId: string;
  status: BookingDecision;
}

export interface CreateExternalBookingRequest {
  startAt: string;
  endAt: string;
  externalReference?: string | null;
}

export interface ExternalBookingResponse {
  blockId: string;
  facilityId: string;
  startAt: string;
  endAt: string;
  status: string;
  externalReference: string | null;
}
export interface FacilityBusySlot {
  startAt: string;
  endAt: string;
  kind: string;
  status: string;
}

export interface FacilityFreeSlot {
  startAt: string;
  endAt: string;
  durationMinutes: number;
}

export interface FacilityCalendarResponse {
  facilityId: string;
  openingHours: string | null;
  from: string;
  to: string;
  busySlots: FacilityBusySlot[];
  freeSlots: FacilityFreeSlot[];
}