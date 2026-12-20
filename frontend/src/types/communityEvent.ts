export interface CreateCommunityEventRequest {
  facilityId: string;
  sportId: string;
  title?: string | null;
  startAt: string;
  endAt: string;
  expiresAt?: string | null;
}

export interface CreateCommunityEventResponse {
  id: string;
  facilityId: string;
  sportId: string;
  title: string | null;
  startAt: string;
  endAt: string;
  status: string;
  active: boolean;
  inviteToken: string;
  invitePath: string;
  expiresAt: string | null;
}

export interface PublicCommunityEventResponse {
  title: string | null;
  sportName: string;
  sportCode: string;
  facilityName: string;
  facilityAddress: string | null;
  latitude: number;
  longitude: number;
  indoor: boolean;
  startAt: string;
  endAt: string;
  eventStatus: string;
  active: boolean;
  weather: {
    available: boolean;
    temperature: number | null;
    windSpeedKph: number | null;
    isRaining: boolean | null;
    summary: string | null;
    status: 'GREEN' | 'RED' | 'NEUTRAL';
    scorePercent: number | null;
    riskFactors: string[];
  };
}