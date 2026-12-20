import { apiRequest } from './api/client';

import type {
  CreateReportRequest,
  DataReportDetail,
  DataReportSummary,
  ReportStatus,
  ReviewReportRequest,
  UpdateReportedFacilityRequest,
} from '../types/reports';

/**
 * Submits a player's report about a public facility for admin review.
 */
export async function createReport(
  facilityId: string,
  request: CreateReportRequest,
): Promise<DataReportDetail> {
  return apiRequest<DataReportDetail>(
    `facilities/${encodeURIComponent(facilityId)}/reports`,
    {
      method: 'POST',
      body: JSON.stringify(request),
    },
  );
}

/**
 * Retrieves all data reports for administrators.
 * Optionally filters the list by report status.
 */
export async function getAdminReports(
  status?: ReportStatus,
): Promise<DataReportSummary[]> {
  const endpoint = status
    ? `admin/reports?status=${encodeURIComponent(status)}`
    : 'admin/reports';

  return apiRequest<DataReportSummary[]>(endpoint);
}

/**
 * Retrieves the full details of one data report.
 */
export async function getAdminReportById(
  id: string,
): Promise<DataReportDetail> {
  return apiRequest<DataReportDetail>(
    `admin/reports/${encodeURIComponent(id)}`,
  );
}

/**
 * Changes the opening hours and/or maintenance status of the reported facility.
 * Omitted fields keep their current value.
 */
export async function updateReportedFacility(
  reportId: string,
  request: UpdateReportedFacilityRequest,
): Promise<DataReportDetail> {
  return apiRequest<DataReportDetail>(
    `admin/reports/${encodeURIComponent(reportId)}/facility`,
    {
      method: 'PATCH',
      body: JSON.stringify(request),
    },
  );
}

/**
 * Approves or rejects a data report.
 * The backend requires a rejection reason when the decision is REJECTED.
 */
export async function reviewAdminReport(
  id: string,
  request: ReviewReportRequest,
): Promise<DataReportDetail> {
  return apiRequest<DataReportDetail>(
    `admin/reports/${encodeURIComponent(id)}`,
    {
      method: 'PATCH',
      body: JSON.stringify(request),
    },
  );
}