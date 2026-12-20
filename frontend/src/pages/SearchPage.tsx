import { useRef, useState, type FormEvent } from 'react';

import SearchResults from '../components/search/SearchResults';
import FacilityBooking from '../components/search/FacilityBooking';
import { getFacilities } from '../services/facilityService';
import type { FacilitySummary } from '../types/facility';
import {
  createLocalDateTime,
  validateSearchForm,
  toLocalDateInputValue,
} from './searchValidation';

import type {
  SearchFormErrors,
  SearchFormValues,
  SportCode,
} from './searchValidation';

import type { SearchResultsState } from '../types/search';

import './SearchPage.css';

function SearchPage() {
  const [values, setValues] = useState<SearchFormValues>({
    sport: '',
    date: '',
    startTime: '',
    durationMinutes: '',
  });

  const [errors, setErrors] = useState<SearchFormErrors>({});
  const [resultsState, setResultsState] = useState<SearchResultsState>('idle');
  const [results, setResults] = useState<FacilitySummary[]>([]);
  const [period, setPeriod] = useState<{ startAt: Date; endAt: Date } | null>(null);
  const searchVersion = useRef(0);

  const currentDate = new Date();

  const maximumDate = new Date(
    currentDate.getTime() + 5 * 24 * 60 * 60 * 1000,
  );

  const minimumDateValue = toLocalDateInputValue(currentDate);
  const maximumDateValue = toLocalDateInputValue(maximumDate);

  function updateField<K extends keyof SearchFormValues>(
    field: K,
    value: SearchFormValues[K],
  ) {
    setValues((current) => ({
      ...current,
      [field]: value,
    }));

    const fieldsToClear: (keyof SearchFormValues)[] = [field];

    // При промяна на датата се променя валидността
    // както на началния час, така и на продължителността.
    if (field === 'date') {
      fieldsToClear.push('startTime', 'durationMinutes');
    }

    // При промяна на началния час се променя
    // валидността на целия избран период.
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

    clearResults();
  }

  function clearResults() {
    searchVersion.current += 1;
    setResultsState('idle');
    setResults([]);
    setPeriod(null);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    clearResults();

    const validationErrors = validateSearchForm(values);

    setErrors(validationErrors);

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    const version = searchVersion.current;
    const startAt = createLocalDateTime(values.date, values.startTime);
    const endAt = new Date(startAt.getTime() + Number(values.durationMinutes) * 60_000);
    setResultsState('loading');

    try {
      const facilities = await getFacilities({ sport: values.sport });
      if (version !== searchVersion.current) return;
      setResults(facilities);
      setPeriod({ startAt, endAt });
      setResultsState(facilities.length ? 'success' : 'empty');
    } catch {
      if (version === searchVersion.current) setResultsState('error');
    }
  }

  function handleReset() {
    setValues({
      sport: '',
      date: '',
      startTime: '',
      durationMinutes: '',
    });

    setErrors({});
    clearResults();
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

              <input
                id="search-duration"
                type="number"
                min="1"
                step="1"
                value={values.durationMinutes}
                onChange={(event) =>
                  updateField(
                    'durationMinutes',
                    event.target.value,
                  )
                }
                placeholder="Например 60"
                aria-invalid={Boolean(errors.durationMinutes)}
                aria-describedby={
                  errors.durationMinutes
                    ? 'search-duration-error'
                    : 'search-duration-hint'
                }
                required
              />

              <span
                className="search-field-hint"
                id="search-duration-hint"
              >
                Въведи цял брой минути.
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
              >
                Потърси спортен терен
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

        <section className="search-results-card">
          <div className="search-card-heading">
            <h2>Подходящи спортни обекти</h2>
            <p>
              Наличността на управляваните обекти се проверява при резервация.
            </p>
          </div>

          <SearchResults
            state={resultsState}
            results={results.map((facility) => ({
              facilityId: facility.id,
              name: facility.name,
              address: facility.address,
              facilityTypeLabel: facility.indoor ? 'Закрит' : 'Открит',
              managementTypeLabel: facility.managementType === 'MANAGED' ? 'Управляван' : 'Обществен',
              distanceLabel: null,
              availabilityLabel: facility.managementType === 'MANAGED'
                ? 'Проверява се при резервация'
                : 'Свободен достъп',
              weatherStatus: 'unknown',
              weatherStatusLabel: 'Няма прогноза',
              weatherScore: null,
              weatherReason: null,
              indoorAlternatives: [],
            }))}
            renderAction={(facilityId) => {
              const facility = results.find((result) => result.id === facilityId);
              return period && facility?.managementType === 'MANAGED'
                ? <FacilityBooking facility={facility} {...period} />
                : null;
            }}
          />
        </section>
      </div>
    </section>
  );
}

export default SearchPage;
