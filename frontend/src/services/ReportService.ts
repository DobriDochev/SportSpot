import { apiRequest } from './api/client';

import type {
  DataReportDetail,
  DataReportSummary,
  ReportStatus,
  ReviewReportRequest,
} from '../types/reports';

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
