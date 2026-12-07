import type {
  SearchResultViewModel,
  SearchResultsState,
} from '../../types/search';

import './SearchResults.css';

interface SearchResultsProps {
  state: SearchResultsState;
  results: SearchResultViewModel[];
  errorMessage?: string | null;
  onRetry?: () => void;
  onSelectResult?: (facilityId: string) => void;
}

function SearchResults({
  state,
  results,
  errorMessage,
  onRetry,
  onSelectResult,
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
              <span className="search-result-label">Метеорологична оценка</span>
              <strong>
                {result.weatherScore !== null
                  ? `${result.weatherScore}%`
                  : 'Няма данни'}
              </strong>
            </div>
          </div>

          {result.weatherReason && (
            <div className="search-weather-reason">
              <strong>Причина:</strong> {result.weatherReason}
            </div>
          )}

          {result.indoorAlternatives.length > 0 && (
            <div className="search-alternatives">
              <h4>Предложени закрити алтернативи</h4>

              {result.indoorAlternatives.map((alternative) => (
                <div
                  className="search-alternative-item"
                  key={alternative.facilityId}
                >
                  <div>
                    <strong>{alternative.name}</strong>
                    <span>{alternative.address}</span>
                  </div>

                  <span>{alternative.availabilityLabel}</span>
                </div>
              ))}
            </div>
          )}

          {onSelectResult && (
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
