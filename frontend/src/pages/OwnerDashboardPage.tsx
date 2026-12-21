import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';

import './OwnerDashboardPage.css';

import { ApiError } from '../services/api/client';
import {
  createExternalBooking,
  decideBooking,
  getFacilityCalendar,
  getOwnerFacilities,
  getPendingBookings,
} from '../services/ownerBookingService';

import type { FacilitySummary } from '../types/facility';
import type {
  BookingDecision,
  FacilityCalendarResponse,
  OwnerPendingBooking,
} from '../types/booking';

interface FeedbackMessage {
  type: 'success' | 'error';
  text: string;
}

function getSofiaDate(value = new Date()): string {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Europe/Sofia',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(value);

  const getPart = (type: string) =>
    parts.find((part) => part.type === type)?.value ?? '';

  return `${getPart('year')}-${getPart('month')}-${getPart('day')}`;
}

function toLocalInstant(date: string, time: string): string | null {
  const [year, month, day] = date.split('-').map(Number);
  const [hours, minutes] = time.split(':').map(Number);

  if (
    !year || !month || !day ||
    Number.isNaN(hours) || Number.isNaN(minutes)
  ) {
    return null;
  }

  const value = new Date(year, month - 1, day, hours, minutes, 0, 0);

  if (Number.isNaN(value.getTime())) {
    return null;
  }

  return value.toISOString();
}

function getDayRange(date: string): { from: string; to: string } | null {
  const [year, month, day] = date.split('-').map(Number);

  if (!year || !month || !day) {
    return null;
  }

  const start = new Date(year, month - 1, day);
  const end = new Date(year, month - 1, day + 1);

  if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())) {
    return null;
  }

  return {
    from: start.toISOString(),
    to: end.toISOString(),
  };
}

function formatDateInput(isoDate: string): string {
  const [year, month, day] = isoDate.split('-');
  if (!year || !month || !day) {
    return isoDate;
  }
  return `${day}/${month}/${year}`;
}
function parseDayMonthYear(value: string): string | null {
  const match = value.trim().match(/^(\d{2})\/(\d{2})\/(\d{4})$/);
  if (!match) {
    return null;
  }
  const day = Number(match[1]);
  const month = Number(match[2]);
  const year = Number(match[3]);
  const date = new Date(year, month - 1, day);
  if (
    date.getFullYear() !== year ||
    date.getMonth() !== month - 1 ||
    date.getDate() !== day
  ) {
    return null;
  }
  return `${match[3]}-${match[2]}-${match[1]}`;
}

function formatDateTime(value: string | null): string {
  if (!value) {
    return '—';
  }

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) {
    return value;
  }

   return new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Europe/Sofia',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(date);
}

function formatTimeRange(start: string, end: string): string {
  const options: Intl.DateTimeFormatOptions = {
    timeZone: 'Europe/Sofia',
    hour: '2-digit',
    minute: '2-digit',
  };

  return `${new Date(start).toLocaleTimeString('bg-BG', options)} – ${new Date(end).toLocaleTimeString('bg-BG', options)}`;
}

function getErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return 'Сесията ти е изтекла. Влез отново в профила си.';
    }

    if (error.status === 403) {
      return 'Нямаш права за тази операция или нямаш активен спортен обект.';
    }

    if (error.status === 409) {
      return 'Този часови интервал вече е зает или заявката вече е обработена. Обнови информацията.';
    }

    return error.message || fallback;
  }

  return fallback;
}

function getBookingStatusLabel(status: string): string {
  const labels: Record<string, string> = {
    PENDING: 'Чакаща',
    CONFIRMED: 'Потвърдена',
    REJECTED: 'Отхвърлена',
    EXPIRED: 'Изтекла',
    ACTIVE: 'Активна',
  };

  return labels[status] ?? status;
}

function getBookingStatusClass(status: string): string {
  return status.toLowerCase().replace(/[^a-z0-9-]/g, '');
}

function OwnerDashboardPage() {
  const [facilities, setFacilities] = useState<FacilitySummary[]>([]);
  const [selectedFacilityId, setSelectedFacilityId] = useState('');

  const [pendingBookings, setPendingBookings] = useState<OwnerPendingBooking[]>([]);
  const [isLoadingFacilities, setIsLoadingFacilities] = useState(true);
  const [isLoadingPending, setIsLoadingPending] = useState(true);
  const [facilitiesError, setFacilitiesError] = useState<string | null>(null);
  const [pendingError, setPendingError] = useState<string | null>(null);

  const [processingBookingId, setProcessingBookingId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const [calendarDate, setCalendarDate] = useState(getSofiaDate());
  const [calendarDateInput, setCalendarDateInput] = useState(formatDateInput(getSofiaDate()));
  const [calendar, setCalendar] = useState<FacilityCalendarResponse | null>(null);
  const [isLoadingCalendar, setIsLoadingCalendar] = useState(true);
  const [calendarError, setCalendarError] = useState<string | null>(null);
  const [calendarReloadKey, setCalendarReloadKey] = useState(0);

  const [bookingDate, setBookingDate] = useState(formatDateInput(getSofiaDate()));
  const [startTime, setStartTime] = useState('18:00');
  const [endTime, setEndTime] = useState('19:00');
  const [externalReference, setExternalReference] = useState('');
  const [isSubmittingExternal, setIsSubmittingExternal] = useState(false);

  const today = getSofiaDate();
  const selectedFacility = facilities.find(
    (facility) => facility.id === selectedFacilityId,
  );

  useEffect(() => {
    let isCancelled = false;

    getOwnerFacilities()
      .then((result) => {
        if (isCancelled) return;

        setFacilities(result);
        setFacilitiesError(null);

        setSelectedFacilityId((current) => {
          if (current && result.some((facility) => facility.id === current)) {
            return current;
          }

          return result[0]?.id ?? '';
        });
      })
      .catch((error: unknown) => {
        if (isCancelled) return;

        setFacilities([]);
        setFacilitiesError(
          getErrorMessage(error, 'Спортните обекти не можаха да бъдат заредени.'),
        );
      })
      .finally(() => {
        if (!isCancelled) {
          setIsLoadingFacilities(false);
        }
      });

    return () => {
      isCancelled = true;
    };
  }, []);

  useEffect(() => {
    let isCancelled = false;

    getPendingBookings()
      .then((result) => {
        if (isCancelled) return;

        setPendingBookings(result);
        setPendingError(null);
      })
      .catch((error: unknown) => {
        if (isCancelled) return;

        setPendingBookings([]);
        setPendingError(
          getErrorMessage(error, 'Заявките за резервации не можаха да бъдат заредени.'),
        );
      })
      .finally(() => {
        if (!isCancelled) {
          setIsLoadingPending(false);
        }
      });

    return () => {
      isCancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!selectedFacilityId) {
      return;
    }

    const range = getDayRange(calendarDate);

    if (!range) {
      return;
    }

    let isCancelled = false;

    getFacilityCalendar(selectedFacilityId, range.from, range.to)
      .then((result) => {
        if (!isCancelled) {
          setCalendar(result);
          setCalendarError(null);
        }
      })
      .catch((error: unknown) => {
        if (!isCancelled) {
          setCalendar(null);
          setCalendarError(
            getErrorMessage(error, 'Календарът не можа да бъде зареден.'),
          );
        }
      })
      .finally(() => {
        if (!isCancelled) {
          setIsLoadingCalendar(false);
        }
      });

    return () => {
      isCancelled = true;
    };
  }, [selectedFacilityId, calendarDate, calendarReloadKey]);

  async function refreshPendingBookings() {
    setIsLoadingPending(true);
    setPendingError(null);

    try {
      setPendingBookings(await getPendingBookings());
    } catch (error) {
      setPendingError(
        getErrorMessage(error, 'Заявките не можаха да бъдат обновени.'),
      );
    } finally {
      setIsLoadingPending(false);
    }
  }

  function reloadCalendar() {
    setIsLoadingCalendar(true);
    setCalendarError(null);
    setCalendarReloadKey((key) => key + 1);
  }

  async function handleBookingDecision(
    booking: OwnerPendingBooking,
    decision: BookingDecision,
  ) {
    if (decision === 'REJECTED') {
      const confirmed = window.confirm(
        'Сигурен ли си, че искаш да отхвърлиш тази заявка за резервация?',
      );

      if (!confirmed) return;
    }

    setProcessingBookingId(booking.id);
    setFeedback(null);

    try {
      await decideBooking(booking.id, decision);

      setPendingBookings((current) =>
        current.filter((item) => item.id !== booking.id),
      );

      setFeedback({
        type: 'success',
        text: decision === 'CONFIRMED'
          ? 'Резервацията беше приета успешно.'
          : 'Резервацията беше отхвърлена.',
      });

      reloadCalendar();
    } catch (error) {
      setFeedback({
        type: 'error',
        text: getErrorMessage(error, 'Заявката не можа да бъде обработена.'),
      });

      void refreshPendingBookings();
      reloadCalendar();
    } finally {
      setProcessingBookingId(null);
    }
  }

  async function handleCreateExternalBooking(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFeedback(null);

    if (!selectedFacilityId) {
      setFeedback({
        type: 'error',
        text: 'Първо избери спортен обект.',
      });
      return;
    }

    const isoBookingDate = parseDayMonthYear(bookingDate);
    if (!isoBookingDate) {
      setFeedback({
        type: 'error',
        text: 'Въведи валидна дата във формат дд/мм/гггг.',
      });
      return;
    }
    const startAt = toLocalInstant(isoBookingDate, startTime);
    const endAt = toLocalInstant(isoBookingDate, endTime);

    if (!startAt || !endAt) {
      setFeedback({
        type: 'error',
        text: 'Въведените дата или час са невалидни.',
      });
      return;
    }

    if (new Date(startAt).getTime() <= Date.now()) {
      setFeedback({
        type: 'error',
        text: 'Началото на резервацията трябва да бъде в бъдещето.',
      });
      return;
    }

    if (new Date(endAt).getTime() <= new Date(startAt).getTime()) {
      setFeedback({
        type: 'error',
        text: 'Крайният час трябва да бъде след началния час.',
      });
      return;
    }

    setIsSubmittingExternal(true);

    try {
      await createExternalBooking(selectedFacilityId, {
        startAt,
        endAt,
        externalReference: externalReference.trim() || null,
      });

      setFeedback({
        type: 'success',
        text: 'Външната резервация беше добавена успешно и вече блокира този часови интервал.',
      });

      setExternalReference('');
      setCalendarDate(isoBookingDate);
      setCalendarDateInput(bookingDate);
      reloadCalendar();
    } catch (error) {
      setFeedback({
        type: 'error',
        text: getErrorMessage(error, 'Външната резервация не можа да бъде добавена.'),
      });

      reloadCalendar();
    } finally {
      setIsSubmittingExternal(false);
    }
  }

  function renderPendingBookings() {
    if (isLoadingPending) {
      return <p className="owner-state">Зареждане на заявките…</p>;
    }

    if (pendingError) {
      return (
        <div className="owner-state" role="alert">
          <p>{pendingError}</p>
          <button
            type="button"
            className="owner-secondary-button"
            onClick={() => void refreshPendingBookings()}
          >
            Опитай отново
          </button>
        </div>
      );
    }

    if (pendingBookings.length === 0) {
      return (
        <div className="owner-empty-state">
          <span aria-hidden="true">✓</span>
          <strong>Няма чакащи заявки</strong>
          <p>Когато играч заяви резервация за твой обект, тя ще се появи тук.</p>
        </div>
      );
    }

    return (
      <ul className="owner-booking-list" aria-label="Чакащи заявки за резервация">
        {pendingBookings.map((booking) => {
          const facility = facilities.find(
            (item) => item.id === booking.facilityId,
          );
          const isProcessing = processingBookingId === booking.id;

          return (
            <li className="owner-booking-item" key={booking.id}>
              <div className="owner-booking-item-header">
                <div>
                  <h3>{facility?.name ?? 'Спортен обект'}</h3>
                  <p>{facility?.address ?? 'Адресът не е наличен'}</p>
                </div>
                <span className="owner-status owner-status--pending">
                  Чакаща
                </span>
              </div>

              <dl className="owner-booking-details">
                <dt>Начало</dt>
                <dd>{formatDateTime(booking.startAt)}</dd>

                <dt>Край</dt>
                <dd>{formatDateTime(booking.endAt)}</dd>

                {booking.expiresAt && (
                  <>
                    <dt>Заявката изтича</dt>
                    <dd>{formatDateTime(booking.expiresAt)}</dd>
                  </>
                )}
              </dl>

              <p className="owner-booking-id">
                Номер на заявка: {booking.id.slice(0, 8)}
              </p>

              <div className="owner-booking-actions">
                <button
                  type="button"
                  className="owner-approve-button"
                  onClick={() => void handleBookingDecision(booking, 'CONFIRMED')}
                  disabled={isProcessing}
                >
                  {isProcessing ? 'Обработване…' : 'Приеми'}
                </button>
                <button
                  type="button"
                  className="owner-reject-button"
                  onClick={() => void handleBookingDecision(booking, 'REJECTED')}
                  disabled={isProcessing}
                >
                  Отхвърли
                </button>
              </div>
            </li>
          );
        })}
      </ul>
    );
  }

  function renderCalendar() {
    if (!getDayRange(calendarDate)) {
      return (
        <p className="owner-state owner-state--error" role="alert">
          Избраната дата е невалидна.
        </p>
      );
    }

    if (isLoadingCalendar) {
      return <p className="owner-state">Зареждане на календара…</p>;
    }

    if (calendarError) {
      return <p className="owner-state owner-state--error" role="alert">{calendarError}</p>;
    }

    if (!calendar) {
      return <p className="owner-state">Няма налични календарни данни.</p>;
    }

    const visibleFreeSlots = calendar.freeSlots.slice(0, 12);
    const remainingFreeSlots = calendar.freeSlots.length - visibleFreeSlots.length;

    return (
      <div className="owner-calendar-content">
        {calendar.openingHours && (
          <p className="owner-opening-hours">
            <strong>Работно време:</strong> {calendar.openingHours}
          </p>
        )}

        <div className="owner-calendar-columns">
          <section className="owner-calendar-section">
            <h3>Заети интервали</h3>

            {calendar.busySlots.length === 0 ? (
              <p className="owner-calendar-empty">Няма отчетени заети интервали за тази дата.</p>
            ) : (
              <ul className="owner-slot-list">
                {calendar.busySlots.map((slot, index) => {
                  const isExternal = slot.kind === 'EXTERNAL_BLOCK';

                  return (
                    <li className="owner-slot-item" key={`${slot.startAt}-${index}`}>
                      <span className={`owner-slot-icon ${isExternal ? 'owner-slot-icon--external' : ''}`}>
                        {isExternal ? '↗' : '●'}
                      </span>
                      <span className="owner-slot-info">
                        <strong>{formatTimeRange(slot.startAt, slot.endAt)}</strong>
                        <small>{isExternal ? 'Външна резервация' : 'Резервация от играч'}</small>
                      </span>
                      <span className={`owner-status owner-status--${getBookingStatusClass(slot.status)}`}>
                        {getBookingStatusLabel(slot.status)}
                      </span>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>

          <section className="owner-calendar-section">
            <h3>Свободни часове</h3>

            {visibleFreeSlots.length === 0 ? (
              <p className="owner-calendar-empty">Няма свободни часове за избраната дата.</p>
            ) : (
              <>
                <ul className="owner-free-slot-list">
                  {visibleFreeSlots.map((slot) => (
                    <li key={`${slot.startAt}-${slot.endAt}`}>
                      <span>{formatTimeRange(slot.startAt, slot.endAt)}</span>
                      <small>{slot.durationMinutes} мин.</small>
                    </li>
                  ))}
                </ul>
                {remainingFreeSlots > 0 && (
                  <p className="owner-more-slots">
                    Показани са 12 от общо {calendar.freeSlots.length} свободни интервала.
                  </p>
                )}
              </>
            )}
          </section>
        </div>
      </div>
    );
  }

  return (
    <section className="owner-page">
      <header className="owner-page-heading">
        <span className="eyebrow">ПАНЕЛ ЗА УПРАВЛЕНИЕ</span>
        <h1>Управление на резервациите</h1>
        <p>
          Преглеждай заявките от играчи, приемай или отхвърляй резервации
          и добавяй ангажименти, направени извън SportSpot.
        </p>
      </header>

      {feedback && (
        <div
          className={`owner-feedback owner-feedback--${feedback.type}`}
          role={feedback.type === 'error' ? 'alert' : 'status'}
        >
          <span>{feedback.type === 'success' ? '✓' : '!'}</span>
          {feedback.text}
        </div>
      )}

      <div className="owner-summary-grid">
        <article className="owner-summary-card">
          <span className="owner-summary-icon">🏟️</span>
          <div>
            <strong>{isLoadingFacilities ? '…' : facilities.length}</strong>
            <span>Мои спортни обекти</span>
          </div>
        </article>

        <article className="owner-summary-card">
          <span className="owner-summary-icon">📩</span>
          <div>
            <strong>{isLoadingPending ? '…' : pendingBookings.length}</strong>
            <span>Чакащи заявки</span>
          </div>
        </article>
      </div>

      <section className="owner-facility-selector">
        <label htmlFor="owner-selected-facility">Избран спортен обект</label>

        {isLoadingFacilities ? (
          <p className="owner-state">Зареждане на спортните обекти…</p>
        ) : facilitiesError ? (
          <div className="owner-state" role="alert">
            <p>{facilitiesError}</p>
            <button
              type="button"
              className="owner-secondary-button"
              onClick={() => window.location.reload()}
            >
              Зареди отново
            </button>
          </div>
        ) : facilities.length === 0 ? (
          <p className="owner-state">
            Все още нямаш активни спортни обекти, които да управляваш.
          </p>
        ) : (
          <select
            id="owner-selected-facility"
            value={selectedFacilityId}
            onChange={(event) => {
              setSelectedFacilityId(event.target.value);
              setFeedback(null);
              setIsLoadingCalendar(true);
              setCalendarError(null);
            }}
          >
            {facilities.map((facility) => (
              <option value={facility.id} key={facility.id}>
                {facility.name} — {facility.address}
              </option>
            ))}
          </select>
        )}

        {selectedFacility && (
          <p className="owner-facility-meta">
            {selectedFacility.indoor ? 'Закрит обект' : 'Открит обект'}
            {' · '}
            {selectedFacility.sports.map((sport) => sport.name).join(', ') || 'Няма посочени спортове'}
          </p>
        )}
      </section>

      <div className="owner-management-grid">
        <section className="owner-panel">
          <header className="owner-panel-header">
            <div>
              <span className="owner-section-eyebrow">ЗАЯВКИ ОТ ИГРАЧИ</span>
              <h2>Чакащи резервации</h2>
            </div>

            <button
              type="button"
              className="owner-secondary-button"
              onClick={() => void refreshPendingBookings()}
              disabled={isLoadingPending}
            >
              {isLoadingPending ? 'Зареждане…' : 'Обнови'}
            </button>
          </header>

          {renderPendingBookings()}
        </section>

        <section className="owner-panel">
          <header className="owner-panel-header">
            <div>
              <span className="owner-section-eyebrow">РЪЧНО ДОБАВЯНЕ</span>
              <h2>Външна резервация</h2>
            </div>
            <span className="owner-panel-icon">＋</span>
          </header>

          <p className="owner-panel-description">
            Добави резервация, направена по телефон, на място или чрез друга платформа.
            Избраният интервал ще бъде блокиран в календара.
          </p>

          <form className="owner-external-form" onSubmit={handleCreateExternalBooking}>
            <div className="owner-form-field">
              <label htmlFor="external-booking-date">Дата *</label>
              <input
                id="external-booking-date"
                type="text"
                inputMode="numeric"
                placeholder="дд/мм/гггг"
                value={bookingDate}
                onChange={(event) => setBookingDate(event.target.value)}
                required
                disabled={!selectedFacilityId || isSubmittingExternal}
              />
              <small>Формат: дд/мм/гггг (например {formatDateInput(today)}).</small>
            </div>

            <div className="owner-form-time-grid">
              <div className="owner-form-field">
                <label htmlFor="external-booking-start">Начален час *</label>
                <input
                  id="external-booking-start"
                  type="time"
                  value={startTime}
                  onChange={(event) => setStartTime(event.target.value)}
                  required
                  disabled={!selectedFacilityId || isSubmittingExternal}
                />
              </div>

              <div className="owner-form-field">
                <label htmlFor="external-booking-end">Краен час *</label>
                <input
                  id="external-booking-end"
                  type="time"
                  value={endTime}
                  onChange={(event) => setEndTime(event.target.value)}
                  required
                  disabled={!selectedFacilityId || isSubmittingExternal}
                />
              </div>
            </div>

            <div className="owner-form-field">
              <label htmlFor="external-booking-reference">
                Бележка или външен номер
              </label>
              <input
                id="external-booking-reference"
                type="text"
                value={externalReference}
                maxLength={255}
                placeholder="Например: резервация по телефон"
                onChange={(event) => setExternalReference(event.target.value)}
                disabled={!selectedFacilityId || isSubmittingExternal}
              />
              <small>Незадължително поле, до 255 символа.</small>
            </div>

            <button
              type="submit"
              className="owner-submit-button"
              disabled={!selectedFacilityId || isSubmittingExternal}
            >
              {isSubmittingExternal ? 'Записване…' : 'Добави резервация'}
            </button>
          </form>
        </section>
      </div>

      <section className="owner-panel owner-calendar-panel">
        <header className="owner-panel-header owner-calendar-header">
          <div>
            <span className="owner-section-eyebrow">НАЛИЧНОСТ НА ОБЕКТА</span>
            <h2>Календар и заетост</h2>
            <p>Преглед на потвърдените резервации, чакащите заявки и външните ангажименти.</p>
          </div>

          <div className="owner-calendar-date">
            <label htmlFor="owner-calendar-date">Избери дата</label>
            <input
              id="owner-calendar-date"
              type="text"
              inputMode="numeric"
              placeholder="дд/мм/гггг"
              value={calendarDateInput}
              onChange={(event) => {
                const nextValue = event.target.value;
                setCalendarDateInput(nextValue);
                const parsed = parseDayMonthYear(nextValue);
                if (parsed) {
                  setCalendarDate(parsed);
                  setIsLoadingCalendar(true);
                  setCalendarError(null);
                }
              }}
              disabled={!selectedFacilityId}
            />
          </div>
        </header>

        {selectedFacilityId ? (
          renderCalendar()
        ) : (
          <p className="owner-state">Избери спортен обект, за да видиш календара.</p>
        )}
      </section>
    </section>
  );
}

export default OwnerDashboardPage;