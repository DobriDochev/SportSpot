import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';

import './AdminDashboardPage.css';

import OpeningHoursEditor from '../components/admin/OpeningHoursEditor';
import { ApiError } from '../services/api/client';
import {
  DAYS,
  formatOpeningHours,
  toOpeningHoursByDay,
  toWeekHours,
  validateWeekHours,
} from '../services/openingHours';
import {
  getAdminReportById,
  getAdminReports,
  reviewAdminReport,
  updateReportedFacility,
} from '../services/reportService';

import type { WeekHours } from '../services/openingHours';
import type {
  DataReportDetail,
  DataReportSummary,
  ReportStatus,
  ReportTargetField,
} from '../types/reports';

type StatusFilter = ReportStatus | 'ALL';

interface FeedbackMessage {
  type: 'success' | 'error';
  text: string;
}

const STATUS_FILTERS: { value: StatusFilter; label: string }[] = [
  { value: 'OPEN', label: 'Отворени' },
  { value: 'APPROVED', label: 'Одобрени' },
  { value: 'REJECTED', label: 'Отхвърлени' },
  { value: 'ALL', label: 'Всички' },
];

const STATUS_LABELS: Record<ReportStatus, string> = {
  OPEN: 'Отворен',
  APPROVED: 'Одобрен',
  REJECTED: 'Отхвърлен',
};

const TARGET_FIELD_LABELS: Record<ReportTargetField, string> = {
  MAINTENANCE_STATUS: 'Състояние на поддръжка',
  OPENING_HOURS: 'Работно време',
};

const MAINTENANCE_STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'Активен',
  UNDER_MAINTENANCE: 'В ремонт',
};

const MAX_REJECTION_REASON_LENGTH = 1000;

function formatDateTime(value: string | null): string {
  if (!value) {
    return '—';
  }

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) {
    return value;
  }

  return date.toLocaleString('bg-BG', {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}

function getErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return 'Сесията ти е изтекла. Влез отново в профила си.';
    }

    if (error.status === 403) {
      return 'Нямаш права за тази административна операция.';
    }

    return error.message || fallback;
  }

  return fallback;
}

function toSummary(detail: DataReportDetail): DataReportSummary {
  return {
    id: detail.id,
    facilityId: detail.facilityId,
    facilityName: detail.facilityName,
    facilityManagementType: detail.facilityManagementType,
    reporterDisplayName: detail.reporterDisplayName,
    category: detail.category,
    description: detail.description,
    targetField: detail.targetField,
    proposedValue: detail.proposedValue,
    status: detail.status,
    createdAt: detail.createdAt,
  };
}

function StatusBadge({ status }: { status: ReportStatus }) {
  return (
    <span className={`report-status report-status--${status.toLowerCase()}`}>
      {STATUS_LABELS[status]}
    </span>
  );
}

function getCurrentFieldValue(report: DataReportDetail): string | null {
  if (report.targetField === 'MAINTENANCE_STATUS') {
    return report.currentMaintenanceStatus;
  }

  if (report.targetField === 'OPENING_HOURS') {
    return (
      report.currentOpeningHours &&
      formatOpeningHours(report.currentOpeningHours)
    );
  }

  return null;
}

interface FacilityUpdateFormProps {
  report: DataReportDetail;
  onUpdated: (report: DataReportDetail) => void;
}

function FacilityUpdateForm({ report, onUpdated }: FacilityUpdateFormProps) {
  const [editedWeek, setEditedWeek] = useState<WeekHours | null>(null);
  const [editedStatus, setEditedStatus] = useState<string | null>(null);
  const [isSaving, setIsSaving] = useState(false);
  const [message, setMessage] = useState<FeedbackMessage | null>(null);

  const currentWeek = toWeekHours(report.currentOpeningHoursByDay);
  const currentStatus = report.currentMaintenanceStatus ?? '';
  const week = editedWeek ?? currentWeek;
  const openingHoursByDay = toOpeningHoursByDay(week);
  const currentHoursByDay = toOpeningHoursByDay(currentWeek);
  const status = editedStatus ?? currentStatus;
  const hoursChanged = DAYS.some(
    ({ value }) => openingHoursByDay[value] !== currentHoursByDay[value],
  );
  const statusChanged = status !== currentStatus;

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const hoursError = hoursChanged ? validateWeekHours(week) : null;

    if (hoursError) {
      setMessage({ type: 'error', text: hoursError });
      return;
    }

    setIsSaving(true);
    setMessage(null);

    try {
      const updated = await updateReportedFacility(report.id, {
        ...(hoursChanged && { openingHoursByDay }),
        ...(statusChanged && { maintenanceStatus: status }),
      });
      onUpdated(updated);
      setEditedWeek(null);
      setEditedStatus(null);
      setMessage({ type: 'success', text: 'Данните за обекта са обновени.' });
    } catch (error) {
      setMessage({
        type: 'error',
        text: getErrorMessage(
          error,
          'Данните за обекта не можаха да бъдат обновени.',
        ),
      });
    } finally {
      setIsSaving(false);
    }
  }

  return (
    <form className="admin-facility-form" onSubmit={handleSubmit} noValidate>
      <h3>Промяна на данните за обекта</h3>

      <OpeningHoursEditor
        value={week}
        disabled={isSaving}
        onChange={(value) => {
          setEditedWeek(value);
          setMessage(null);
        }}
      />

      <div className="form-field">
        <label htmlFor="facility-maintenance-status">
          Състояние на поддръжка
        </label>
        <select
          id="facility-maintenance-status"
          value={status}
          disabled={isSaving}
          onChange={(event) => {
            setEditedStatus(event.target.value);
            setMessage(null);
          }}
        >
          {!(currentStatus in MAINTENANCE_STATUS_LABELS) && (
            <option value={currentStatus}>{currentStatus || '—'}</option>
          )}
          {Object.entries(MAINTENANCE_STATUS_LABELS).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </select>
      </div>

      {message && (
        <p
          className={`admin-feedback admin-feedback--${message.type}`}
          role={message.type === 'error' ? 'alert' : 'status'}
        >
          {message.text}
        </p>
      )}

      <button
        type="submit"
        className="admin-secondary-button"
        disabled={isSaving || (!hoursChanged && !statusChanged)}
      >
        {isSaving ? 'Запазване…' : 'Запази промените'}
      </button>
    </form>
  );
}

function AdminDashboardPage() {
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('OPEN');
  const [reports, setReports] = useState<DataReportSummary[]>([]);
  const [isLoadingList, setIsLoadingList] = useState(true);
  const [listError, setListError] = useState<string | null>(null);

  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [selectedReport, setSelectedReport] =
    useState<DataReportDetail | null>(null);
  const [isLoadingDetail, setIsLoadingDetail] = useState(false);
  const [detailError, setDetailError] = useState<string | null>(null);

  const [isRejecting, setIsRejecting] = useState(false);
  const [rejectionReason, setRejectionReason] = useState('');
  const [rejectionError, setRejectionError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let isCancelled = false;

    getAdminReports(statusFilter === 'ALL' ? undefined : statusFilter)
      .then((result) => {
        if (!isCancelled) {
          setReports(result);
          setListError(null);
        }
      })
      .catch((error: unknown) => {
        if (!isCancelled) {
          setReports([]);
          setListError(
            getErrorMessage(error, 'Сигналите не можаха да бъдат заредени.'),
          );
        }
      })
      .finally(() => {
        if (!isCancelled) {
          setIsLoadingList(false);
        }
      });

    return () => {
      isCancelled = true;
    };
  }, [statusFilter, reloadKey]);

  function changeStatusFilter(filter: StatusFilter) {
    if (filter === statusFilter) {
      return;
    }

    setIsLoadingList(true);
    setStatusFilter(filter);
  }

  function reloadReports() {
    setIsLoadingList(true);
    setReloadKey((key) => key + 1);
  }

  function resetReviewForm() {
    setIsRejecting(false);
    setRejectionReason('');
    setRejectionError(null);
  }

  async function handleSelectReport(id: string) {
    setSelectedId(id);
    setSelectedReport(null);
    setDetailError(null);
    setFeedback(null);
    resetReviewForm();
    setIsLoadingDetail(true);

    try {
      setSelectedReport(await getAdminReportById(id));
    } catch (error) {
      setDetailError(
        getErrorMessage(error, 'Детайлите на сигнала не можаха да бъдат заредени.'),
      );
    } finally {
      setIsLoadingDetail(false);
    }
  }

  function applyReviewedReport(updated: DataReportDetail) {
    setSelectedReport(updated);
    setReports((current) =>
      current.map((report) =>
        report.id === updated.id ? toSummary(updated) : report,
      ),
    );
    resetReviewForm();
  }

  async function handleApprove() {
    if (!selectedReport) {
      return;
    }

    setIsSubmitting(true);
    setFeedback(null);

    try {
      const updated = await reviewAdminReport(selectedReport.id, {
        decision: 'APPROVED',
      });
      applyReviewedReport(updated);
      setFeedback({ type: 'success', text: 'Сигналът беше одобрен успешно.' });
    } catch (error) {
      setFeedback({
        type: 'error',
        text: getErrorMessage(error, 'Сигналът не можа да бъде одобрен.'),
      });
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleReject(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    if (!selectedReport) {
      return;
    }

    const reason = rejectionReason.trim();

    if (!reason) {
      setRejectionError('Мотивът за отказ е задължителен.');
      return;
    }

    if (reason.length > MAX_REJECTION_REASON_LENGTH) {
      setRejectionError(
        `Мотивът може да е най-много ${MAX_REJECTION_REASON_LENGTH} символа.`,
      );
      return;
    }

    setIsSubmitting(true);
    setFeedback(null);

    try {
      const updated = await reviewAdminReport(selectedReport.id, {
        decision: 'REJECTED',
        rejectionReason: reason,
      });
      applyReviewedReport(updated);
      setFeedback({ type: 'success', text: 'Сигналът беше отхвърлен.' });
    } catch (error) {
      setFeedback({
        type: 'error',
        text: getErrorMessage(error, 'Сигналът не можа да бъде отхвърлен.'),
      });
    } finally {
      setIsSubmitting(false);
    }
  }

  function renderReportList() {
    if (isLoadingList) {
      return <p className="admin-reports-state">Зареждане на сигналите…</p>;
    }

    if (listError) {
      return (
        <div className="admin-reports-state" role="alert">
          <p>{listError}</p>
          <button
            type="button"
            className="admin-secondary-button"
            onClick={reloadReports}
          >
            Опитай отново
          </button>
        </div>
      );
    }

    if (reports.length === 0) {
      return (
        <p className="admin-reports-state">
          Няма сигнали в тази категория.
        </p>
      );
    }

    return (
      <ul className="admin-report-list" aria-label="Списък със сигнали">
        {reports.map((report) => (
          <li key={report.id}>
            <button
              type="button"
              className={`admin-report-item${
                report.id === selectedId ? ' admin-report-item--active' : ''
              }`}
              aria-current={report.id === selectedId ? 'true' : undefined}
              onClick={() => void handleSelectReport(report.id)}
            >
              <span className="admin-report-item-top">
                <strong>{report.facilityName}</strong>
                <StatusBadge status={report.status} />
              </span>
              <span className="admin-report-item-category">
                {report.category}
              </span>
              <span className="admin-report-item-description">
                {report.description}
              </span>
              <span className="admin-report-item-meta">
                {report.reporterDisplayName} · {formatDateTime(report.createdAt)}
              </span>
            </button>
          </li>
        ))}
      </ul>
    );
  }

  function renderReviewActions(report: DataReportDetail) {
    if (report.status !== 'OPEN') {
      return null;
    }

    if (!isRejecting) {
      return (
        <div className="admin-review-actions">
          <button
            type="button"
            className="admin-approve-button"
            onClick={() => void handleApprove()}
            disabled={isSubmitting}
          >
            Одобри
          </button>
          <button
            type="button"
            className="admin-reject-button"
            onClick={() => {
              setIsRejecting(true);
              setFeedback(null);
            }}
            disabled={isSubmitting}
          >
            Отхвърли
          </button>
        </div>
      );
    }

    return (
      <form className="admin-reject-form" onSubmit={handleReject} noValidate>
        <div className="form-field">
          <label htmlFor="rejection-reason">Мотив за отказ *</label>
          <textarea
            id="rejection-reason"
            value={rejectionReason}
            maxLength={MAX_REJECTION_REASON_LENGTH}
            rows={4}
            aria-invalid={rejectionError ? 'true' : 'false'}
            aria-describedby={rejectionError ? 'rejection-reason-error' : undefined}
            onChange={(event) => {
              setRejectionReason(event.target.value);
              setRejectionError(null);
            }}
          />
          {rejectionError && (
            <span id="rejection-reason-error" className="form-error">
              {rejectionError}
            </span>
          )}
        </div>
        <div className="admin-review-actions">
          <button
            type="submit"
            className="admin-reject-button"
            disabled={isSubmitting || !rejectionReason.trim()}
          >
            Потвърди отказа
          </button>
          <button
            type="button"
            className="admin-secondary-button"
            onClick={resetReviewForm}
            disabled={isSubmitting}
          >
            Отказ
          </button>
        </div>
      </form>
    );
  }

  function renderDetails() {
    if (!selectedId) {
      return (
        <p className="admin-reports-state">
          Избери сигнал от списъка, за да видиш подробностите.
        </p>
      );
    }

    if (isLoadingDetail) {
      return <p className="admin-reports-state">Зареждане на детайлите…</p>;
    }

    if (detailError || !selectedReport) {
      return (
        <p className="admin-reports-state" role="alert">
          {detailError ?? 'Сигналът не е намерен.'}
        </p>
      );
    }

    const report = selectedReport;
    const currentValue = getCurrentFieldValue(report);

    return (
      <article className="admin-report-detail" aria-label="Детайли на сигнала">
        <header className="admin-report-detail-header">
          <h2>{report.facilityName}</h2>
          <StatusBadge status={report.status} />
        </header>

        {feedback && (
          <p
            className={`admin-feedback admin-feedback--${feedback.type}`}
            role={feedback.type === 'error' ? 'alert' : 'status'}
          >
            {feedback.text}
          </p>
        )}

        <dl className="admin-report-fields">
          <dt>Категория</dt>
          <dd>{report.category}</dd>

          <dt>Описание</dt>
          <dd className="admin-report-description">{report.description}</dd>

          <dt>Подател</dt>
          <dd>{report.reporterDisplayName}</dd>

          <dt>Подаден на</dt>
          <dd>{formatDateTime(report.createdAt)}</dd>

          {report.targetField && (
            <>
              <dt>Поле за корекция</dt>
              <dd>{TARGET_FIELD_LABELS[report.targetField]}</dd>

              <dt>Текуща стойност</dt>
              <dd>{currentValue || '—'}</dd>

              <dt>Предложена стойност</dt>
              <dd>{report.proposedValue || '—'}</dd>
            </>
          )}

          {report.status !== 'OPEN' && (
            <>
              <dt>Обработен от</dt>
              <dd>{report.reviewedByDisplayName ?? '—'}</dd>

              <dt>Обработен на</dt>
              <dd>{formatDateTime(report.reviewedAt)}</dd>
            </>
          )}

          {report.status === 'REJECTED' && (
            <>
              <dt>Мотив за отказ</dt>
              <dd className="admin-report-description">
                {report.rejectionReason ?? '—'}
              </dd>
            </>
          )}
        </dl>

        {report.status === 'OPEN' && report.targetField && (
          <p className="admin-report-hint">
            При одобрение предложената стойност ще бъде приложена към обекта.
          </p>
        )}

        <FacilityUpdateForm
          key={report.id}
          report={report}
          onUpdated={(updated) =>
            setSelectedReport((current) =>
              current?.id === updated.id ? updated : current,
            )
          }
        />

        {renderReviewActions(report)}
      </article>
    );
  }

  return (
    <section className="admin-page">
      <div className="admin-page-heading">
        <span className="eyebrow">АДМИНИСТРАТИВЕН ПАНЕЛ</span>
        <h1>Сигнали за неточности</h1>
        <p>
          Преглеждай подадените от потребителите сигнали за спортните обекти,
          одобрявай корекциите или ги отхвърляй с мотив.
        </p>
      </div>

      <div
        className="admin-status-filters"
        role="group"
        aria-label="Филтър по статус"
      >
        {STATUS_FILTERS.map((filter) => (
          <button
            key={filter.value}
            type="button"
            className={`admin-filter-button${
              statusFilter === filter.value ? ' admin-filter-button--active' : ''
            }`}
            aria-pressed={statusFilter === filter.value}
            onClick={() => changeStatusFilter(filter.value)}
          >
            {filter.label}
          </button>
        ))}
      </div>

      <div className="admin-reports-layout">
        <div className="admin-reports-list-panel">{renderReportList()}</div>
        <div className="admin-reports-detail-panel">{renderDetails()}</div>
      </div>
    </section>
  );
}

export default AdminDashboardPage;