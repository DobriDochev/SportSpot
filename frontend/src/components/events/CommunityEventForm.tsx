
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

function formatDateInput(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');

  return `${day}/${month}/${year}`;
}

function parseDayMonthYear(value: string): {
  year: number;
  month: number;
  day: number;
} | null {
  const match = value.trim().match(/^(\d{2})\/(\d{2})\/(\d{4})$/);
  if (!match) {
    return null;
  }
  const day = Number(match[1]);
  const month = Number(match[2]);
  const year = Number(match[3]);
  const parsed = new Date(year, month - 1, day);
  if (
    parsed.getFullYear() !== year ||
    parsed.getMonth() !== month - 1 ||
    parsed.getDate() !== day
  ) {
    return null;
  }
  return { year, month, day };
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

    const parsedDate = parseDayMonthYear(date);
    if (!date.trim()) {
      validationErrors.date = 'Моля, въведи дата.';
    } else if (!parsedDate) {
      validationErrors.date = 'Въведи валидна дата във формат дд/мм/гггг.';
    }

    if (!startTime) {
      validationErrors.startTime =
        'Моля, избери начален час.';
    }

    const duration = Number(durationMinutes);

    if (!durationMinutes.trim()) {
      validationErrors.durationMinutes =
        'Моля, избери продължителност.';
    } else if (
      !Number.isInteger(duration) ||
      duration < 30 ||
      duration > 480 ||
      duration % 30 !== 0
    ) {
      validationErrors.durationMinutes =
        'Продължителността трябва да е между 30 и 480 минути на стъпки от 30 минути.';
    }

     if (parsedDate && startTime) {
      const [hours, minutes] = startTime.split(':').map(Number);

      const selectedStart = new Date(
        parsedDate.year,
        parsedDate.month - 1,
        parsedDate.day,
        hours,
        minutes,
      );

      if (!Number.isFinite(selectedStart.getTime())) {
        validationErrors.date = 'Моля, въведи валидна дата.';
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

    const parsedDate = parseDayMonthYear(date);
    if (!parsedDate) {
      return;
    }
    const [hours, minutes] = startTime.split(':').map(Number);

    const selectedStart = new Date(
      parsedDate.year,
      parsedDate.month - 1,
      parsedDate.day,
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
            type="text"
            inputMode="numeric"
            placeholder="дд/мм/гггг"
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
          <small style={{ color: 'var(--color-muted)', fontSize: '11px' }}>
            Формат: дд/мм/гггг (например {formatDateInput(new Date())}).
          </small>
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

            <select
              id="community-event-duration"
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
            >
              <option value="">Избери продължителност</option>
              {Array.from({ length: 16 }, (_, index) => (index + 1) * 30).map((minutes) => {
                const hours = Math.floor(minutes / 60);
                const rem = minutes % 60;
                const label = hours === 0
                  ? `${minutes} мин.`
                  : rem === 0
                    ? `${minutes} мин. (${hours} ч.)`
                    : `${minutes} мин. (${hours} ч. ${rem} мин.)`;
                return (
                  <option key={minutes} value={String(minutes)}>
                    {label}
                  </option>
                );
              })}
            </select>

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
