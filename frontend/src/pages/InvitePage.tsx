import { useEffect, useState } from 'react';
import { useParams } from 'react-router';

import CommunityEventInviteView, {
  type CommunityEventInviteViewModel,
  type CommunityEventInviteState,
} from '../components/events/CommunityEventInviteView';

import { getCommunityEventByToken } from '../services/communityEventService';
import { ApiError } from '../services/api/client';

function formatDate(value: string): string {
  const date = new Date(value);

  if (Number.isNaN(date.getTime())) {
    return 'Не е посочена';
  }

  return new Intl.DateTimeFormat('bg-BG', {
    dateStyle: 'long',
    timeZone: 'Europe/Sofia',
  }).format(date);
}

function formatTime(value: string): string {
  const date = new Date(value);

  if (Number.isNaN(date.getTime())) {
    return 'Не е посочен';
  }

  return new Intl.DateTimeFormat('bg-BG', {
    hour: '2-digit',
    minute: '2-digit',
    timeZone: 'Europe/Sofia',
  }).format(date);
}

function formatDuration(startAt: string, endAt: string): string {
  const start = new Date(startAt).getTime();
  const end = new Date(endAt).getTime();

  if (
    !Number.isFinite(start) ||
    !Number.isFinite(end) ||
    end <= start
  ) {
    return 'Не е посочена';
  }

  const totalMinutes = Math.round((end - start) / 60_000);
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;

  if (hours === 0) {
    return `${minutes} мин.`;
  }

  if (minutes === 0) {
    return `${hours} ч.`;
  }

  return `${hours} ч. ${minutes} мин.`;
}

function getEventStatusLabel(status: string, active: boolean): string {
  switch (status.toUpperCase()) {
    case 'ACTIVE':
      return active ? 'Активно събитие' : 'Неактивно събитие';
    case 'EXPIRED':
      return 'Изтекло събитие';
    case 'CANCELLED':
    case 'CANCELED':
      return 'Отменено събитие';
    default:
      return status ? `Статус: ${status}` : 'Неизвестен статус';
  }
}

function InvitePage() {
  const { token } = useParams<{ token: string }>();

  const [state, setState] =
    useState<CommunityEventInviteState>('loading');

  const [event, setEvent] =
    useState<CommunityEventInviteViewModel | null>(null);

  const [errorMessage, setErrorMessage] = useState<string | null>(
    null,
  );

  useEffect(() => {
    let cancelled = false;

    async function loadInvite() {
      if (!token) {
        setState('invalid');
        setEvent(null);
        return;
      }

      setState('loading');
      setEvent(null);
      setErrorMessage(null);

      try {
        const response = await getCommunityEventByToken(token);

        if (cancelled) {
          return;
        }

        if (!response.active) {
          setState('expired');
          return;
        }

        const weatherStatus: CommunityEventInviteViewModel['weatherStatus'] =
          !response.weather.available || response.weather.status === 'NEUTRAL'
            ? 'unknown'
            : response.weather.status === 'GREEN'
              ? 'favorable'
              : response.weather.status === 'RED'
                ? 'unfavorable'
                : 'unknown';

        const weatherStatusLabel =
          weatherStatus === 'favorable'
            ? 'Подходящи условия'
            : weatherStatus === 'unfavorable'
              ? 'Неблагоприятни условия'
              : 'Няма налична прогноза';

        const viewModel: CommunityEventInviteViewModel = {
          sportName: response.sportName,
          facilityName: response.facilityName,
          facilityAddress: response.facilityAddress ?? '',
          latitude: response.latitude,
          longitude: response.longitude,
          dateLabel: formatDate(response.startAt),
          timeLabel: formatTime(response.startAt),
          durationLabel: formatDuration(
            response.startAt,
            response.endAt,
          ),
          weatherStatus,
          weatherStatusLabel,
          weatherScore: response.weather.scorePercent,
          weatherReason: response.weather.summary,
          weatherRiskFactors: response.weather.riskFactors,
          eventStatusLabel: getEventStatusLabel(
            response.eventStatus,
            response.active,
          ),
        };

        setEvent(viewModel);
        setState('success');
      } catch (error) {
        if (cancelled) {
          return;
        }

        if (error instanceof ApiError) {
          if (error.status === 404 || error.status === 410) {
            setState('invalid');
          } else {
            setErrorMessage(error.message);
            setState('error');
          }
        } else {
          setErrorMessage(
            'Не успяхме да се свържем със сървъра. Провери връзката си и опитай отново по-късно.',
          );
          setState('error');
        }
      }
    }

    void loadInvite();

    return () => {
      cancelled = true;
    };
  }, [token]);

  return (
    <CommunityEventInviteView
      state={state}
      event={event}
      errorMessage={errorMessage}
    />
  );
}

export default InvitePage;