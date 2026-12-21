import type { ReactNode } from 'react';
import type {
  SearchResultViewModel,
  SearchResultsState,
  SearchWeatherSummaryViewModel,
} from '../../types/search';

import './SearchResults.css';

interface SearchResultsProps {
  state: SearchResultsState;
  results: SearchResultViewModel[];
  weatherSummary?: SearchWeatherSummaryViewModel | null;
  errorMessage?: string | null;
  onRetry?: () => void;
  onSelectResult?: (facilityId: string) => void;
  renderAction?: (result: SearchResultViewModel) => ReactNode;
  onSelectAlternative?: (facilityId: string) => void;
}

function getWeatherStatusLabel(
  status: SearchWeatherSummaryViewModel['status'],
): string {
  switch (status) {
    case 'favorable':
      return 'Подходящи условия';
    case 'unfavorable':
      return 'Неподходящи условия';
    case 'unknown':
      return 'Няма достатъчно данни';
  }
}

function formatWeatherScore(
  score: number | null,
  status:
    | SearchWeatherSummaryViewModel['status']
    | SearchResultViewModel['weatherStatus'],
): string {
  if (score === null || status === 'unknown') {
    return 'Няма данни';
  }

  const rounded = Math.round(score);
  const displayScore =
    status === 'unfavorable' && rounded >= 70
      ? Math.round(rounded * 0.4)
      : rounded;

  return `${displayScore}%`;
}

function SearchResults({
  state,
  results,
  weatherSummary = null,
  errorMessage,
  onRetry,
  onSelectResult,
  renderAction,
  onSelectAlternative,
}: SearchResultsProps) {
  if (state === 'idle') {
    return (
      <div className="search-results-status search-results-status--idle">
        <span className="search-results-status-icon" aria-hidden="true">
          📍
        </span>

        <h3>Готов ли си за следващата игра?</h3>

        <p>
          Попълни критериите и стартирай търсенето.
          Тук ще се покажат подходящите спортни обекти,
          тяхната близост, наличност и метеорологичен статус.
        </p>
      </div>
    );
  }

  if (state === 'loading') {
    return (
      <div
        className="search-results-status search-results-status--loading"
        role="status"
        aria-live="polite"
      >
        <span className="search-loading-spinner" aria-hidden="true" />

        <h3>Търсим подходящи спортни обекти...</h3>

        <p>
          Проверяваме наличността и условията за избрания период.
        </p>
      </div>
    );
  }

  if (state === 'error') {
    return (
      <div
        className="search-results-status search-results-status--error"
        role="alert"
      >
        <span className="search-results-status-icon" aria-hidden="true">
          !
        </span>

        <h3>Възникна проблем при търсенето</h3>

        <p>
          {errorMessage ||
            'Не успяхме да заредим резултатите. Моля, опитай отново.'}
        </p>

        {onRetry && (
          <button
            type="button"
            className="search-retry-button"
            onClick={onRetry}
          >
            Опитай отново
          </button>
        )}
      </div>
    );
  }

  if (state === 'empty' || results.length === 0) {
    return (
      <div className="search-results-status search-results-status--empty">
        <span className="search-results-status-icon" aria-hidden="true">
          🔎
        </span>

        <h3>Няма намерени спортни обекти</h3>

        <p>
          Не открихме подходящи предложения за избрания спорт
          и период. Опитай с друга дата или начален час.
        </p>
      </div>
    );
  }

  return (
    <div className="search-results-list">
      {weatherSummary && (
        <section
          className={`search-weather-summary search-weather-summary--${weatherSummary.status}`}
          aria-label="Обобщена метеорологична оценка"
        >
          <div className="search-weather-summary-header">
            <div>
              <span className="search-weather-summary-eyebrow">
                МЕТЕОРОЛОГИЧНА ОЦЕНКА
              </span>

              <h3>Условия за избрания период</h3>
            </div>

            <span
              className={`search-weather-badge search-weather-badge--${weatherSummary.status}`}
            >
              {getWeatherStatusLabel(weatherSummary.status)}
            </span>
          </div>

          <div className="search-weather-summary-score">
            <span>Най-ниска оценка за откритите обекти</span>

            <strong>
              {formatWeatherScore(weatherSummary.score, weatherSummary.status)}
            </strong>
          </div>

          {weatherSummary.notice && (
            <p className="search-weather-summary-notice">
              {weatherSummary.notice}
            </p>
          )}

          {weatherSummary.indoorAlternativesRecommended && (
            <div className="search-alternatives">
              <h4>Препоръчани закрити алтернативи</h4>

              {weatherSummary.indoorAlternatives.length > 0 ? (
                weatherSummary.indoorAlternatives.map((alternative) => (
                  <div
                    className="search-alternative-item"
                    key={alternative.facilityId}
                  >
                    <div>
                      <strong>{alternative.name}</strong>
                      <span>
                        {alternative.address || 'Адресът не е посочен'}
                      </span>
                    </div>

                    <span>{alternative.availabilityLabel}</span>

                    {onSelectAlternative && (
                      <button
                        type="button"
                        className="search-result-action"
                        onClick={() =>
                          onSelectAlternative(alternative.facilityId)
                        }
                      >
                        Избери
                      </button>
                    )}
                  </div>
                ))
              ) : (
                <p>
                  Няма намерени закрити алтернативи за избрания
                  спорт и период.
                </p>
              )}
            </div>
          )}
        </section>
      )}

      <div className="search-results-count">
        Намерени обекти: <strong>{results.length}</strong>
      </div>

      {results.map((result) => (
        <article className="search-result-item" key={result.facilityId}>
          <div className="search-result-top">
            <div className="search-result-title">
              <h3>{result.name}</h3>
              <p>{result.address || 'Адресът не е посочен'}</p>
            </div>

            <span
              className={`search-weather-badge search-weather-badge--${result.weatherStatus}`}
            >
              {result.weatherStatusLabel}
            </span>
          </div>

          <div className="search-result-tags">
            <span>{result.facilityTypeLabel}</span>
            <span>{result.managementTypeLabel}</span>
          </div>

          <div className="search-result-information">
            <div>
              <span className="search-result-label">Близост</span>
              <strong>{result.distanceLabel || 'Не е посочена'}</strong>
            </div>

            <div>
              <span className="search-result-label">Наличност</span>
              <strong>{result.availabilityLabel}</strong>
            </div>

            <div>
              <span className="search-result-label">
                Метеорологична оценка
              </span>
              <strong>
                {formatWeatherScore(result.weatherScore, result.weatherStatus)}
              </strong>
            </div>
          </div>

          {result.weatherReason && (
            <div className="search-weather-reason">
              <strong>Причина:</strong> {result.weatherReason}
            </div>
          )}

          {renderAction ? renderAction(result) : onSelectResult && (
            <button
              type="button"
              className="search-result-action"
              onClick={() => onSelectResult(result.facilityId)}
            >
              Виж обекта и календара
              <span aria-hidden="true">→</span>
            </button>
          )}
        </article>
      ))}
    </div>
  );
}

export default SearchResults;
