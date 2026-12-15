
import { useState, type FormEvent } from 'react';

import type { SportSummary } from '../../types/facility';

import './CommunityEventForm.css';

export interface CommunityEventFacility {
  id: string;
  name: string;
  address: string;
  managementType: 'PUBLIC' | 'MANAGED';
  sports: SportSummary[];
}

export interface CommunityEventFormValues {
  facilityId: string;
  sportId: string;
  startAt: string;
  endAt: string;
}

interface CommunityEventFormProps {
  facility: CommunityEventFacility;
  onCreate: (
    values: CommunityEventFormValues,
  ) => void | Promise<void>;
  isSubmitting?: boolean;
  errorMessage?: string | null;
}

type FormErrors = Partial<
  Record<
    'sportId' | 'date' | 'startTime' | 'durationMinutes',
    string
  >
>;

function toLocalDateInputValue(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');

  return `${year}-${month}-${day}`;
}

function CommunityEventForm({
  facility,
  onCreate,
  isSubmitting = false,
  errorMessage,
}: CommunityEventFormProps) {
  const [sportId, setSportId] = useState(
    facility.sports[0]?.id ?? '',
  );
  const [date, setDate] = useState('');
  const [startTime, setStartTime] = useState('');
  const [durationMinutes, setDurationMinutes] = useState('');
  const [errors, setErrors] = useState<FormErrors>({});

  if (facility.managementType !== 'PUBLIC') {
    return null;
  }

  function validateForm(): FormErrors {
    const validationErrors: FormErrors = {};

    if (!sportId || !facility.sports.some((sport) => sport.id === sportId)) {
      validationErrors.sportId = 'Моля, избери спорт.';
    }

    if (!date) {
      validationErrors.date = 'Моля, избери дата.';
    }

    if (!startTime) {
      validationErrors.startTime =
        'Моля, избери начален час.';
    }

    const duration = Number(durationMinutes);

    if (!durationMinutes.trim()) {
      validationErrors.durationMinutes =
        'Моля, въведи продължителност.';
    } else if (
      !Number.isInteger(duration) ||
      duration <= 0
    ) {
      validationErrors.durationMinutes =
        'Продължителността трябва да бъде положително цяло число.';
    }

    if (date && startTime) {
      const [year, month, day] = date.split('-').map(Number);
      const [hours, minutes] = startTime.split(':').map(Number);

      const selectedStart = new Date(
        year,
        month - 1,
        day,
        hours,
        minutes,
      );

      if (!Number.isFinite(selectedStart.getTime())) {
        validationErrors.date = 'Моля, избери валидна дата.';
      } else if (selectedStart <= new Date()) {
        validationErrors.startTime =
          'Началният час трябва да бъде в бъдещето.';
      }
    }

    return validationErrors;
  }

  async function handleSubmit(
    event: FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault();

    const validationErrors = validateForm();
    setErrors(validationErrors);

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    const [year, month, day] = date.split('-').map(Number);
    const [hours, minutes] = startTime.split(':').map(Number);

    const selectedStart = new Date(
      year,
      month - 1,
      day,
      hours,
      minutes,
    );

    const selectedEnd = new Date(
      selectedStart.getTime() +
        Number(durationMinutes) * 60_000,
    );

    await onCreate({
      facilityId: facility.id,
      sportId,
      startAt: selectedStart.toISOString(),
      endAt: selectedEnd.toISOString(),
    });
  }

  return (
    <section className="community-event-form-card">
      <div className="community-event-heading">
        <span className="eyebrow">
          СПОРТЪТ СЪБИРА ХОРА
        </span>

        <h2>Създай спортна среща</h2>

        <p>
          Организирай групова спортна активност и покани
          други участници чрез публичен линк.
        </p>
      </div>

      <div className="community-event-facility">
        <span className="community-event-facility-label">
          Избран обществен терен
        </span>

        <strong>{facility.name}</strong>

        <span>
          {facility.address || 'Адресът не е посочен'}
        </span>

        <span className="community-event-public-badge">
          Обществен терен – координация на група
        </span>
      </div>

      <div
        className="community-event-warning"
        role="note"
      >
        <strong>Важно: теренът не се резервира ексклузивно.</strong>

        <p>
          Създаването на събитие служи за координация
          между участниците. То не създава резервация
          и не блокира календара на обществения терен.
        </p>
      </div>

      <form
        className="community-event-form"
        onSubmit={handleSubmit}
        noValidate
      >
        <div className="community-event-field">
          <label htmlFor="community-event-sport">
            Спорт <span aria-hidden="true">*</span>
          </label>

          <select
            id="community-event-sport"
            value={sportId}
            onChange={(event) => {
              setSportId(event.target.value);
              setErrors((current) => ({
                ...current,
                sportId: undefined,
              }));
            }}
            aria-invalid={Boolean(errors.sportId)}
            aria-describedby={
              errors.sportId
                ? 'community-event-sport-error'
                : undefined
            }
            required
            disabled={facility.sports.length === 0}
          >
            <option value="">Избери спорт</option>

            {facility.sports.map((sport) => (
              <option key={sport.id} value={sport.id}>
                {sport.name}
              </option>
            ))}
          </select>

          {errors.sportId && (
            <span
              className="community-event-field-error"
              id="community-event-sport-error"
            >
              {errors.sportId}
            </span>
          )}

          {facility.sports.length === 0 && (
            <span className="community-event-field-error">
              За този обект няма налична информация за спортовете.
            </span>
          )}
        </div>

        <div className="community-event-field">
          <label htmlFor="community-event-date">
            Дата <span aria-hidden="true">*</span>
          </label>

          <input
            id="community-event-date"
            type="date"
            min={toLocalDateInputValue(new Date())}
            value={date}
            onChange={(event) => {
              setDate(event.target.value);
              setErrors((current) => ({
                ...current,
                date: undefined,
                startTime: undefined,
              }));
            }}
            aria-invalid={Boolean(errors.date)}
            aria-describedby={
              errors.date ? 'community-event-date-error' : undefined
            }
            required
          />

          {errors.date && (
            <span
              className="community-event-field-error"
              id="community-event-date-error"
            >
              {errors.date}
            </span>
          )}
        </div>

        <div className="community-event-fields-row">
          <div className="community-event-field">
            <label htmlFor="community-event-time">
              Начален час <span aria-hidden="true">*</span>
            </label>

            <input
              id="community-event-time"
              type="time"
              value={startTime}
              onChange={(event) => {
                setStartTime(event.target.value);
                setErrors((current) => ({
                  ...current,
                  startTime: undefined,
                }));
              }}
              aria-invalid={Boolean(errors.startTime)}
              aria-describedby={
                errors.startTime
                  ? 'community-event-time-error'
                  : undefined
              }
              required
            />

            {errors.startTime && (
              <span
                className="community-event-field-error"
                id="community-event-time-error"
              >
                {errors.startTime}
              </span>
            )}
          </div>

          <div className="community-event-field">
            <label htmlFor="community-event-duration">
              Продължителност (минути){' '}
              <span aria-hidden="true">*</span>
            </label>

            <input
              id="community-event-duration"
              type="number"
              min="1"
              step="1"
              placeholder="Например 60"
              value={durationMinutes}
              onChange={(event) => {
                setDurationMinutes(event.target.value);
                setErrors((current) => ({
                  ...current,
                  durationMinutes: undefined,
                }));
              }}
              aria-invalid={Boolean(errors.durationMinutes)}
              aria-describedby={
                errors.durationMinutes
                  ? 'community-event-duration-error'
                  : undefined
              }
              required
            />

            {errors.durationMinutes && (
              <span
                className="community-event-field-error"
                id="community-event-duration-error"
              >
                {errors.durationMinutes}
              </span>
            )}
          </div>
        </div>

        {errorMessage && (
          <p
            className="community-event-api-error"
            role="alert"
          >
            {errorMessage}
          </p>
        )}

        <button
          type="submit"
          className="community-event-submit"
          disabled={
            isSubmitting || facility.sports.length === 0
          }
        >
          {isSubmitting
            ? 'Създаване...'
            : 'Създай спортно събитие'}
        </button>
      </form>
    </section>
  );
}

export default CommunityEventForm;
