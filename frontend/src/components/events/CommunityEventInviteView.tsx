import './CommunityEventInviteView.css';

export type CommunityInviteWeatherStatus =
  | 'favorable'
  | 'unfavorable'
  | 'unknown';

export type CommunityEventInviteState =
  | 'loading'
  | 'success'
  | 'invalid'
  | 'expired'
  | 'error';

// Това е frontend view-model, а не потвърден API DTO.
// Ще го свържем с реалния response от SP-309.
export interface CommunityEventInviteViewModel {
  sportName: string;
  facilityName: string;
  facilityAddress: string;
  latitude: number | null;
  longitude: number | null;
  dateLabel: string;
  timeLabel: string;
  durationLabel: string;
  weatherStatus: CommunityInviteWeatherStatus;
  weatherStatusLabel: string;
  weatherScore: number | null;
  weatherReason: string | null;
  weatherRiskFactors: string[];
  eventStatusLabel: string;
}

interface CommunityEventInviteViewProps {
  state: CommunityEventInviteState;
  event?: CommunityEventInviteViewModel | null;
  errorMessage?: string | null;
}

function getMapEmbedUrl(
  latitude: number,
  longitude: number,
): string | null {
  if (
    !Number.isFinite(latitude) ||
    !Number.isFinite(longitude) ||
    latitude < -90 ||
    latitude > 90 ||
    longitude < -180 ||
    longitude > 180
  ) {
    return null;
  }

  const latitudeOffset = 0.004;
  const longitudeOffset = 0.006;

  const boundingBox = [
    longitude - longitudeOffset,
    latitude - latitudeOffset,
    longitude + longitudeOffset,
    latitude + latitudeOffset,
  ].join(',');

  const params = new URLSearchParams({
    bbox: boundingBox,
    layer: 'mapnik',
    marker: `${latitude},${longitude}`,
  });

  return `https://www.openstreetmap.org/export/embed.html?${params.toString()}`;
}

function getMapPageUrl(
  latitude: number,
  longitude: number,
): string {
  return (
    `https://www.openstreetmap.org/?mlat=${latitude}` +
    `&mlon=${longitude}#map=17/${latitude}/${longitude}`
  );
}

function CommunityEventInviteView({
  state,
  event,
  errorMessage,
}: CommunityEventInviteViewProps) {
  if (state === 'loading') {
    return (
      <section className="community-invite-page">
        <div
          className="community-invite-state"
          role="status"
          aria-live="polite"
        >
          <span
            className="community-invite-spinner"
            aria-hidden="true"
          />

          <h1>Зареждаме поканата...</h1>

          <p>
            Проверяваме информацията за спортното събитие.
          </p>
        </div>
      </section>
    );
  }

  if (state === 'invalid') {
    return (
      <section className="community-invite-page">
        <div className="community-invite-state community-invite-state--error">
          <span className="community-invite-state-icon" aria-hidden="true">
            !
          </span>

          <h1>Невалидна покана</h1>

          <p>
            Този линк е невалиден или поканеното събитие
            не съществува.
          </p>

          <a href="/" className="community-invite-home-link">
            Към началната страница
          </a>
        </div>
      </section>
    );
  }

  if (state === 'expired') {
    return (
      <section className="community-invite-page">
        <div className="community-invite-state community-invite-state--expired">
          <span className="community-invite-state-icon" aria-hidden="true">
            ⏱
          </span>

          <h1>Поканата е изтекла</h1>

          <p>
            Това събитие вече не е активно или срокът
            на поканата е изтекъл.
          </p>

          <a href="/" className="community-invite-home-link">
            Разгледай SportSpot
          </a>
        </div>
      </section>
    );
  }

  if (state === 'error') {
    return (
      <section className="community-invite-page">
        <div
          className="community-invite-state community-invite-state--error"
          role="alert"
        >
          <span className="community-invite-state-icon" aria-hidden="true">
            !
          </span>

          <h1>Поканата не може да бъде заредена</h1>

          <p>
            {errorMessage ||
              'Възникна проблем при зареждането на събитието. Опитай отново по-късно.'}
          </p>

          <a href="/" className="community-invite-home-link">
            Към началната страница
          </a>
        </div>
      </section>
    );
  }

  if (!event) {
    return (
      <section className="community-invite-page">
        <div
          className="community-invite-state community-invite-state--error"
          role="alert"
        >
          <h1>Липсва информация за събитието</h1>

          <p>
            Не успяхме да заредим необходимите данни за поканата.
          </p>

          <a href="/" className="community-invite-home-link">
            Към началната страница
          </a>
        </div>
      </section>
    );
  }

  const hasCoordinates =
    event.latitude !== null &&
    event.longitude !== null &&
    Number.isFinite(event.latitude) &&
    Number.isFinite(event.longitude) &&
    event.latitude >= -90 &&
    event.latitude <= 90 &&
    event.longitude >= -180 &&
    event.longitude <= 180;

  const mapEmbedUrl = hasCoordinates
    ? getMapEmbedUrl(event.latitude!, event.longitude!)
    : null;

  const mapPageUrl = hasCoordinates
    ? getMapPageUrl(event.latitude!, event.longitude!)
    : null;

  const hasValidScore =
    event.weatherScore !== null &&
    Number.isFinite(event.weatherScore) &&
    event.weatherScore >= 0 &&
    event.weatherScore <= 100;

  return (
    <section className="community-invite-page">
      <div className="community-invite-heading">
        <span className="eyebrow">
          СПОРТЪТ Е ПО-ЗАБАВЕН ЗАЕДНО
        </span>

        <h1>Покана за спортно събитие</h1>

        <p>
          Получил си покана за групова спортна активност.
          Разгледай подробностите за срещата.
        </p>
      </div>

      <article className="community-invite-card">
        <div className="community-invite-card-heading">
          <div>
            <span className="community-invite-label">
              СПОРТНА СРЕЩА
            </span>

            <h2>{event.sportName}</h2>
          </div>

          <span className="community-invite-event-status">
            {event.eventStatusLabel}
          </span>
        </div>

        <div className="community-invite-public-notice">
          <strong>
            Обществен терен – координация на група
          </strong>

          <p>
            Това събитие не представлява ексклузивна
            резервация на спортния терен. Други посетители
            също могат да използват общественото място.
          </p>
        </div>

        <div className="community-invite-details">
          <div className="community-invite-detail">
            <span>Спортен обект</span>
            <strong>{event.facilityName}</strong>
          </div>

          <div className="community-invite-detail">
            <span>Адрес</span>
            <strong>
              {event.facilityAddress || 'Не е посочен'}
            </strong>
          </div>

          <div className="community-invite-detail">
            <span>Дата</span>
            <strong>{event.dateLabel}</strong>
          </div>

          <div className="community-invite-detail">
            <span>Начален час</span>
            <strong>{event.timeLabel}</strong>
          </div>

          <div className="community-invite-detail">
            <span>Продължителност</span>
            <strong>{event.durationLabel}</strong>
          </div>
        </div>

        <section className="community-invite-weather">
          <div className="community-invite-section-heading">
            <h3>Метеорологични условия</h3>

            <span
              className={`community-invite-weather-badge community-invite-weather-badge--${event.weatherStatus}`}
            >
              {event.weatherStatusLabel}
            </span>
          </div>

          <div className="community-invite-weather-score">
            <strong>
              {hasValidScore
                ? `${Math.round(event.weatherScore!)}%`
                : '—'}
            </strong>

            <span>Метеорологичен скор</span>
          </div>

          {event.weatherStatus === 'unknown' && (
            <p className="community-invite-weather-note">
              Няма достатъчно прогнозни данни за избрания период.
            </p>
          )}

          {event.weatherReason && (
            <p className="community-invite-weather-reason">
              {event.weatherReason}
            </p>
          )}

          {event.weatherRiskFactors.length > 0 && (
            <div className="community-invite-weather-risks">
              <strong>Фактори на риск</strong>
              <ul>
                {event.weatherRiskFactors.map((factor, index) => (
                  <li key={`${factor}-${index}`}>{factor}</li>
                ))}
              </ul>
            </div>
          )}
        </section>

        <section className="community-invite-map-section">
          <div className="community-invite-section-heading">
            <h3>Местоположение</h3>
          </div>

          {mapEmbedUrl && (
            <>
              <iframe
                className="community-invite-map"
                src={mapEmbedUrl}
                title={`Карта на ${event.facilityName}`}
                loading="lazy"
                referrerPolicy="strict-origin-when-cross-origin"
              />

              <a
                className="community-invite-map-link"
                href={mapPageUrl!}
                target="_blank"
                rel="noopener noreferrer"
              >
                Отвори в OpenStreetMap
                <span aria-hidden="true">↗</span>
              </a>
            </>
          )}

          {!mapEmbedUrl && (
            <p className="community-invite-map-unavailable">
              Картата не е налична, защото няма координати за обекта.
            </p>
          )}
        </section>
      </article>
    </section>
  );
}

export default CommunityEventInviteView;
