import { useState } from 'react';

import { apiRequest, ApiError } from '../../services/api/client';
import { getAuthSession } from '../../services/authSession';
import type { FacilitySummary } from '../../types/facility';

interface FacilityBookingProps {
  facility: FacilitySummary;
  startAt: Date;
  endAt: Date;
}

export default function FacilityBooking({ facility, startAt, endAt }: FacilityBookingProps) {
  const [pending, setPending] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState('');
  const session = getAuthSession();
  const durationMinutes = (endAt.getTime() - startAt.getTime()) / 60_000;
  const validDuration = durationMinutes >= 60 && durationMinutes % 30 === 0;
  const format = new Intl.DateTimeFormat('bg-BG', {
    dateStyle: 'medium',
    timeStyle: 'short',
  });

  async function reserve() {
    if (pending || submitted || !validDuration) return;
    setPending(true);
    setError('');

    try {
      await apiRequest(`facilities/${encodeURIComponent(facility.id)}/bookings`, {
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
    <article className="search-result-item">
      <h3>{facility.name}</h3>
      <p>{facility.address || 'Няма посочен адрес.'}</p>
      <p>{facility.indoor ? 'Закрит' : 'Открит'} · {facility.sports.map((sport) => sport.name).join(', ')}</p>
      <p>{format.format(startAt)} – {format.format(endAt)}</p>
      {facility.managementType !== 'MANAGED' ? (
        <p>Това е обществен обект без резервации.</p>
      ) : submitted ? (
        <p role="status">Заявката е изпратена и чака потвърждение от собственика.</p>
      ) : !session ? (
        <p>За резервация <a href="/login">влез като играч</a>.</p>
      ) : session.account.role !== 'PLAYER' ? (
        <p>Само акаунт с роля Player може да подаде резервация.</p>
      ) : (
        <>
          {!validDuration && <p>За резервация избери поне 60 минути, на стъпки от 30 минути.</p>}
          <button type="button" className="search-result-action" disabled={pending || !validDuration} onClick={reserve}>
            {pending ? 'Изпращане…' : 'Резервирай'}
          </button>
        </>
      )}
      {error && <p role="alert">{error}</p>}
    </article>
  );
}
