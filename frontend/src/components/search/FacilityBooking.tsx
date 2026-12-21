import { useState } from 'react';

import { apiRequest, ApiError } from '../../services/api/client';
import { getAuthSession } from '../../services/authSession';

interface FacilityBookingProps {
  facilityId: string;
  startAt: Date;
  endAt: Date;
}

const dateTimeFormat = new Intl.DateTimeFormat('en-GB', {
  timeZone: 'Europe/Sofia',
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
});
const timeOnlyFormat = new Intl.DateTimeFormat('en-GB', {
  timeZone: 'Europe/Sofia',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
});
const dateOnlyFormat = new Intl.DateTimeFormat('en-GB', {
  timeZone: 'Europe/Sofia',
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
});
function formatInterval(startAt: Date, endAt: Date): string {
  if (dateOnlyFormat.format(startAt) === dateOnlyFormat.format(endAt)) {
    return `${dateOnlyFormat.format(startAt)}, ${timeOnlyFormat.format(startAt)} – ${timeOnlyFormat.format(endAt)}`;
  }
  return `${dateTimeFormat.format(startAt)} – ${dateTimeFormat.format(endAt)}`;
}

export default function FacilityBooking({ facilityId, startAt, endAt }: FacilityBookingProps) {
  const [pending, setPending] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState('');
  const session = getAuthSession();
  const durationMinutes = (endAt.getTime() - startAt.getTime()) / 60_000;
  const validDuration = durationMinutes >= 60 && durationMinutes % 30 === 0;

  async function reserve() {
    if (pending || submitted || !validDuration) return;
    setPending(true);
    setError('');

    try {
      await apiRequest(`facilities/${encodeURIComponent(facilityId)}/bookings`, {
        method: 'POST',
        body: JSON.stringify({ startAt: startAt.toISOString(), endAt: endAt.toISOString() }),
      });
      setSubmitted(true);
    } catch (failure) {
      setError(failure instanceof ApiError
        ? failure.message
        : 'Не успяхме да се свържем със сървъра. Опитай отново.');
    } finally {
      setPending(false);
    }
  }

  return (
    <div className="facility-booking">
      <p className="facility-booking-period">
        <strong>Избран интервал:</strong> {formatInterval(startAt, endAt)}
      </p>
      {submitted ? (
        <p className="facility-booking-status" role="status">
          Заявката е изпратена и чака потвърждение от собственика.
        </p>
      ) : !session ? (
        <p className="facility-booking-note">
          За резервация <a href="/login">влез като играч</a>.
        </p>
      ) : session.account.role !== 'PLAYER' ? (
        <p className="facility-booking-note">
          Само акаунт с роля Player може да подаде резервация.
        </p>
      ) : (
        <>
          {!validDuration && (
            <p className="facility-booking-note facility-booking-note--warning">
              За резервация избери поне 60 минути, на стъпки от 30 минути.
            </p>
          )}
          <button
            type="button"
            className="facility-booking-button"
            disabled={pending || !validDuration}
            onClick={reserve}
          >
            {pending ? 'Изпращане…' : 'Резервирай'}
            {!pending && <span aria-hidden="true">→</span>}
          </button>
        </>
      )}
      {error && (
        <p className="facility-booking-error" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}
