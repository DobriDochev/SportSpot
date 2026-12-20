import type { OpeningHoursByDay } from './facility';

export type ReportStatus = 'OPEN' | 'APPROVED' | 'REJECTED';

export type ReportTargetField = 'MAINTENANCE_STATUS' | 'OPENING_HOURS';

export type ReviewDecision = 'APPROVED' | 'REJECTED';

export interface DataReportSummary {
  id: string;
  facilityId: string;
  facilityName: string;
  facilityManagementType: string | null;
  reporterDisplayName: string;
  category: string;
  description: string;
  targetField: ReportTargetField | null;
  proposedValue: string | null;
  status: ReportStatus;
  createdAt: string;
}

export interface DataReportDetail {
  id: string;
  facilityId: string;
  facilityName: string;
  facilityManagementType: string | null;
  currentMaintenanceStatus: string | null;
  currentOpeningHours: string | null;
  currentOpeningHoursByDay: OpeningHoursByDay;
  reporterId: string;
  reporterDisplayName: string;
  category: string;
  description: string;
  targetField: ReportTargetField | null;
  proposedValue: string | null;
  status: ReportStatus;
  rejectionReason: string | null;
  reviewedById: string | null;
  reviewedByDisplayName: string | null;
  reviewedAt: string | null;
  createdAt: string;
}

export interface CreateReportRequest {
  category: string;
  description: string;
}

export interface UpdateReportedFacilityRequest {
  openingHoursByDay?: OpeningHoursByDay;
  maintenanceStatus?: string;
}

export interface ReviewReportRequest {
  decision: ReviewDecision;
  rejectionReason?: string;
}