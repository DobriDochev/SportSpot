
import { apiRequest } from './api/client';

import type {
  CreateCommunityEventRequest,
  CreateCommunityEventResponse,
  PublicCommunityEventResponse,
} from '../types/communityEvent';

/**
 * Създава обществено спортно събитие.
 * Изисква автентикиран потребител с роля PLAYER.
 */
export function createCommunityEvent(
  request: CreateCommunityEventRequest,
): Promise<CreateCommunityEventResponse> {
  return apiRequest<CreateCommunityEventResponse>('events', {
    method: 'POST',
    body: JSON.stringify(request),
  });
}

/**
 * Зарежда публично спортно събитие чрез invite token.
 * Endpoint-ът е достъпен без автентикация.
 */
export function getCommunityEventByToken(
  token: string,
): Promise<PublicCommunityEventResponse> {
  return apiRequest<PublicCommunityEventResponse>(
    `invites/${encodeURIComponent(token)}`,
  );
}
