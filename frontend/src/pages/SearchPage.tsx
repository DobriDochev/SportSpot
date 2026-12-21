
import { useRef, useState, type FormEvent } from 'react';

import SearchResults from '../components/search/SearchResults';
import FacilityBooking from '../components/search/FacilityBooking';
import { ApiError } from '../services/api/client';
import { searchFacilities } from '../services/searchService';
import { mapSearchResponse } from '../services/searchMapper';

import {
  validateSearchForm,
  toLocalDateInputValue,
} from './searchValidation';

import type {
  SearchFormErrors,
  SearchFormValues,
  SportCode,
} from './searchValidation';

import type {
  SearchApiRequest,
} from '../types/searchApi';

import type {
  SearchResultViewModel,
  SearchResultsState,
  SearchWeatherSummaryViewModel,
} from '../types/search';

import './SearchPage.css';

function SearchPage() {
  const [values, setValues] = useState<SearchFormValues>({
    sport: '',
    date: '',
    startTime: '',
    durationMinutes: '',
  });

  const [errors, setErrors] = useState<SearchFormErrors>({});
  const [resultsState, setResultsState] =
    useState<SearchResultsState>('idle');
  const [results, setResults] = useState<SearchResultViewModel[]>([]);
  const [period, setPeriod] = useState<{ startAt: Date; endAt: Date } | null>(null);
  const [weatherSummary, setWeatherSummary] =
    useState<SearchWeatherSummaryViewModel | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const [lastSearchRequest, setLastSearchRequest] =
    useState<SearchApiRequest | null>(null);

  const activeSearchId = useRef(0);

  const currentDate = new Date();

  const maximumDate = new Date(
    currentDate.getTime() + 5 * 24 * 60 * 60 * 1000,
  );

  const minimumDateValue = toLocalDateInputValue(currentDate);
  const maximumDateValue = toLocalDateInputValue(maximumDate);

  async function executeSearch(
    request: SearchApiRequest,
  ): Promise<void> {
    const searchId = ++activeSearchId.current;

    setResultsState('loading');
    setResults([]);
    setWeatherSummary(null);
    setErrorMessage(null);

    try {
      const response = await searchFacilities(request);

      if (searchId !== activeSearchId.current) {
        return;
      }

      const mappedResponse = mapSearchResponse(response);

      setResults(mappedResponse.results);
      setPeriod({ startAt: new Date(response.startAtUtc), endAt: new Date(response.endAtUtc) });
      setWeatherSummary(mappedResponse.weatherSummary);

      setResultsState(
        mappedResponse.results.length > 0 ? 'success' : 'empty',
      );
    } catch (error) {
      if (searchId !== activeSearchId.current) {
        return;
      }

      setResultsState('error');

      if (error instanceof ApiError) {
        setErrorMessage(error.message);
      } else {
        setErrorMessage(
          'Не успяхме да се свържем със сървъра. Провери дали backend работи и опитай отново.',
        );
      }
    }
  }

  function updateField<K extends keyof SearchFormValues>(
    field: K,
    value: SearchFormValues[K],
  ) {
    setValues((current) => ({
      ...current,
      [field]: value,
    }));

    const fieldsToClear: (keyof SearchFormValues)[] = [field];

    if (field === 'date') {
      fieldsToClear.push('startTime', 'durationMinutes');
    }

    if (field === 'startTime') {
      fieldsToClear.push('durationMinutes');
    }

    setErrors((current) => {
      const updatedErrors = { ...current };

      fieldsToClear.forEach((fieldToClear) => {
        delete updatedErrors[fieldToClear];
      });

      return updatedErrors;
    });

    // Променените критерии правят предишните резултати неактуални.
    activeSearchId.current += 1;
    setResultsState('idle');
    setResults([]);
    setWeatherSummary(null);
    setErrorMessage(null);
    setLastSearchRequest(null);
  }

  async function handleSubmit(
    event: FormEvent<HTMLFormElement>,
  ): Promise<void> {
    event.preventDefault();

    const validationErrors = validateSearchForm(values);

    setErrors(validationErrors);

    if (Object.keys(validationErrors).length > 0) {
  return;
}

if (!values.sport || !values.date || !values.startTime) {
  return;
}

const request: SearchApiRequest = {
      sport: values.sport,
      date: values.date,
      startTime: values.startTime,
      durationMinutes: Number(values.durationMinutes),
    };

    setLastSearchRequest(request);

    await executeSearch(request);
  }

  function handleRetry(): void {
    if (lastSearchRequest) {
      void executeSearch(lastSearchRequest);
    }
  }

  function handleReset(): void {
    // Не позволяваме на незавършена заявка да обнови изчистената форма.
    activeSearchId.current += 1;

    setValues({
      sport: '',
      date: '',
      startTime: '',
      durationMinutes: '',
    });

    setErrors({});
    setResultsState('idle');
    setResults([]);
    setWeatherSummary(null);
    setErrorMessage(null);
    setLastSearchRequest(null);
  }

  return (
    <section className="sport-search-page">
      <div className="sport-search-heading">
        <span className="eyebrow">
          НАМЕРИ СВОЕТО СЛЕДВАЩО МЯСТО
        </span>

        <h1>Какво искаш да спортуваш?</h1>

        <p>
          Избери спорт, дата и продължителност.
          SportSpot ще ти помогне да откриеш подходящ терен
          според условията и наличността.
        </p>
      </div>

      <div className="sport-search-layout">
        <section className="search-form-card">
          <div className="search-card-heading">
            <h2>Параметри на търсенето</h2>
            <p>Попълни всички полета, за да продължиш.</p>
          </div>

          <form
            className="sport-search-form"
            onSubmit={handleSubmit}
            noValidate
          >
            <div className="search-form-field search-form-field--full">
              <label htmlFor="search-sport">
                Спорт <span aria-hidden="true">*</span>
              </label>

              <select
                id="search-sport"
                value={values.sport}
                onChange={(event) =>
                  updateField(
                    'sport',
                    event.target.value as SportCode | '',
                  )
                }
                aria-invalid={Boolean(errors.sport)}
                aria-describedby={
                  errors.sport ? 'search-sport-error' : undefined
                }
                required
              >
                <option value="">Избери спорт</option>
                <option value="TABLE_TENNIS">Тенис на маса</option>
                <option value="MINI_FOOTBALL">Минифутбол</option>
                <option value="BASKETBALL">Баскетбол</option>
              </select>

              {errors.sport && (
                <span
                  className="search-field-error"
                  id="search-sport-error"
                >
                  {errors.sport}
                </span>
              )}
            </div>

            <div className="search-form-row">
              <div className="search-form-field">
                <label htmlFor="search-date">
                  Дата <span aria-hidden="true">*</span>
                </label>

                <input
                  id="search-date"
                  type="date"
                  value={values.date}
                  min={minimumDateValue}
                  max={maximumDateValue}
                  onChange={(event) =>
                    updateField('date', event.target.value)
                  }
                  aria-invalid={Boolean(errors.date)}
                  aria-describedby={
                    errors.date
                      ? 'search-date-error'
                      : 'search-date-hint'
                  }
                  required
                />

                <span
                  className="search-field-hint"
                  id="search-date-hint"
                >
                  Избор в рамките на следващите 5 дни.
                </span>

                {errors.date && (
                  <span
                    className="search-field-error"
                    id="search-date-error"
                  >
                    {errors.date}
                  </span>
                )}
              </div>

              <div className="search-form-field">
                <label htmlFor="search-start-time">
                  Начален час <span aria-hidden="true">*</span>
                </label>

                <input
                  id="search-start-time"
                  type="time"
                  value={values.startTime}
                  onChange={(event) =>
                    updateField('startTime', event.target.value)
                  }
                  aria-invalid={Boolean(errors.startTime)}
                  aria-describedby={
                    errors.startTime
                      ? 'search-start-time-error'
                      : undefined
                  }
                  required
                />

                {errors.startTime && (
                  <span
                    className="search-field-error"
                    id="search-start-time-error"
                  >
                    {errors.startTime}
                  </span>
                )}
              </div>
            </div>

            <div className="search-form-field search-form-field--full">
              <label htmlFor="search-duration">
                Продължителност (минути){' '}
                <span aria-hidden="true">*</span>
              </label>

              <select
                id="search-duration"
                value={values.durationMinutes}
                onChange={(event) =>
                  updateField(
                    'durationMinutes',
                    event.target.value,
                  )
                }
                aria-invalid={Boolean(errors.durationMinutes)}
                aria-describedby={
                  errors.durationMinutes
                    ? 'search-duration-error'
                    : 'search-duration-hint'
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

              <span
                className="search-field-hint"
                id="search-duration-hint"
              >
                На стъпки от 30 минути (за резервация са нужни поне 60 мин.).
              </span>

              {errors.durationMinutes && (
                <span
                  className="search-field-error"
                  id="search-duration-error"
                >
                  {errors.durationMinutes}
                </span>
              )}
            </div>

            <div className="search-form-actions">
              <button
                type="submit"
                className="search-submit-button"
                disabled={resultsState === 'loading'}
              >
                {resultsState === 'loading'
                  ? 'Търсим...'
                  : 'Потърси спортен терен'}
                <span aria-hidden="true">→</span>
              </button>

              <button
                type="button"
                className="search-reset-button"
                onClick={handleReset}
              >
                Изчисти
              </button>
            </div>
          </form>
        </section>

        <section
          className="search-results-card"
          aria-busy={resultsState === 'loading'}
        >
          <div className="search-card-heading">
            <h2>Подходящи спортни обекти</h2>
            <p>
              Резултатите ще бъдат подредени според препоръките
              и наличността.
            </p>
          </div>

          <SearchResults
            state={resultsState}
            results={results}
            weatherSummary={weatherSummary}
            errorMessage={errorMessage}
            onRetry={handleRetry}
            renderAction={(result) => period && result.canBook
              ? <FacilityBooking facilityId={result.facilityId} {...period} />
              : null}
          />
        </section>
      </div>
    </section>
  );
}

export default SearchPage;
