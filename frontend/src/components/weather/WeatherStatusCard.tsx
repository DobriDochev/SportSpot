import './WeatherStatusCard.css';

export type WeatherStatus =
  | 'favorable'
  | 'unfavorable'
  | 'unknown';

export interface WeatherRisk {
  factorLabel: string;
  explanation: string;
}

export interface WeatherIndoorAlternative {
  facilityId: string;
  name: string;
  address: string;
  availabilityLabel: string;
}

interface WeatherStatusCardProps {
  status: WeatherStatus;
  score: number | null;
  periodHours: number;
  risk: WeatherRisk | null;
  indoorAlternatives: WeatherIndoorAlternative[];
  forecastUnavailableMessage?: string | null;
  onOpenCalendar: () => void;
  onSelectAlternative?: (facilityId: string) => void;
}

const weatherStatusLabels: Record<WeatherStatus, string> = {
  favorable: 'Подходящи условия',
  unfavorable: 'Неподходящи условия',
  unknown: 'Няма достатъчно данни',
};

function formatScore(score: number): string {
  return Number.isInteger(score)
    ? `${score}%`
    : `${score.toFixed(1)}%`;
}

function WeatherStatusCard({
  status,
  score,
  periodHours,
  risk,
  indoorAlternatives,
  forecastUnavailableMessage,
  onOpenCalendar,
  onSelectAlternative,
}: WeatherStatusCardProps) {
  const hasScore =
    score !== null &&
    Number.isFinite(score) &&
    score >= 0 &&
    score <= 100;

  const isMultiHourPeriod = periodHours > 1;

  const statusLabel = weatherStatusLabels[status];

  return (
    <section
      className={`weather-status-card weather-status-card--${status}`}
      aria-label="Метеорологична пригодност"
    >
      <div className="weather-status-header">
        <div className="weather-status-heading">
          <span className="weather-status-eyebrow">
            МЕТЕОРОЛОГИЧНА ПРИГОДНОСТ
          </span>

          <h3>Условия за избрания период</h3>
        </div>

        <span
          className={`weather-status-badge weather-status-badge--${status}`}
          role="status"
        >
          <span
            className="weather-status-indicator"
            aria-hidden="true"
          />
          {statusLabel}
        </span>
      </div>

      <div className="weather-score-section">
        <div className="weather-score-value">
          {hasScore ? formatScore(score) : '—'}
        </div>

        <div className="weather-score-description">
          <strong>
            {hasScore
              ? isMultiHourPeriod
                ? 'Най-нисък часов скор за периода'
                : 'Метеорологичен скор'
              : 'Няма налична оценка'}
          </strong>

          {isMultiHourPeriod && hasScore && (
            <p>
              Показана е най-ниската часова оценка
              от целия избран период.
            </p>
          )}
        </div>
      </div>

      {status === 'unknown' && (
        <div
          className="weather-information-message"
          role="status"
        >
          <strong>Метеорологичната оценка не е налична.</strong>

          <p>
            {forecastUnavailableMessage ||
              'Няма достатъчно прогнозни данни за избрания период. Това не ограничава достъпа до календара и останалите функционалности.'}
          </p>
        </div>
      )}

      {status === 'unfavorable' && risk && (
        <div className="weather-risk-message">
          <span className="weather-message-label">
            Критичен рисков фактор
          </span>

          <strong>{risk.factorLabel}</strong>

          <p>{risk.explanation}</p>
        </div>
      )}

      {status === 'unfavorable' &&
        indoorAlternatives.length > 0 && (
          <div className="weather-alternatives">
            <div className="weather-alternatives-heading">
              <h4>Закрити алтернативи</h4>

              <span>
                {indoorAlternatives.length}
              </span>
            </div>

            <p>
              Намерени са закрити обекти за същия
              спорт и избрания времеви период.
            </p>

            <div className="weather-alternatives-list">
              {indoorAlternatives.map((alternative) => (
                <article
                  className="weather-alternative"
                  key={alternative.facilityId}
                >
                  <div className="weather-alternative-information">
                    <strong>{alternative.name}</strong>

                    <span>
                      {alternative.address ||
                        'Адресът не е посочен'}
                    </span>

                    <span className="weather-alternative-availability">
                      {alternative.availabilityLabel}
                    </span>
                  </div>

                  {onSelectAlternative && (
                    <button
                      type="button"
                      className="weather-alternative-button"
                      onClick={() =>
                        onSelectAlternative(alternative.facilityId)
                      }
                    >
                      Избери
                      <span aria-hidden="true">→</span>
                    </button>
                  )}
                </article>
              ))}
            </div>
          </div>
        )}

      {status === 'unfavorable' &&
        indoorAlternatives.length === 0 && (
          <div className="weather-no-alternatives">
            Няма върнати закрити алтернативи за
            избрания спорт и период.
          </div>
        )}

      <div className="weather-calendar-action">
        <button
          type="button"
          className="weather-calendar-button"
          onClick={onOpenCalendar}
        >
          Продължи към календара
          <span aria-hidden="true">→</span>
        </button>
      </div>
    </section>
  );
}

export default WeatherStatusCard;
