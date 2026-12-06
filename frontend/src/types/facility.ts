
export type SportCode =
  | 'TABLE_TENNIS'
  | 'MINI_FOOTBALL'
  | 'BASKETBALL';

export interface SportSummary {
  id: string;
  code: SportCode;
  name: string;
}

export interface FacilitySummary {
  id: string;
  name: string;
  address: string;
  latitude: number;
  longitude: number;
  indoor: boolean;
  managementType: 'PUBLIC' | 'MANAGED';
  maintenanceStatus: string;
  sports: SportSummary[];
}

export interface FacilityDetail extends FacilitySummary {
  surface: string | null;
  openingHours: string | null;
  active: boolean;
  ownerDisplayName: string | null;
}

export interface FacilityFilters {
  sport?: SportCode | '';
  indoor?: boolean | null;
}
