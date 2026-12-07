import { useState, type FormEvent } from 'react';

import SearchResults from '../components/search/SearchResults';

import type {
  SearchResultViewModel,
  SearchResultsState,
} from '../types/search';

import './SearchPage.css';

type SportCode =
  | 'TABLE_TENNIS'
  | 'MINI_FOOTBALL'
  | 'BASKETBALL';

interface SearchFormValues {
  sport: SportCode | '';
  date: string;
  startTime: string;
  durationMinutes: string;
}

type SearchFormErrors = Partial<
  Record<keyof SearchFormValues, string>
>;

function toLocalDateInputValue(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');

  return `${year}-${month}-${day}`;
}

function createLocalDateTime(
  dateValue: string,
  timeValue: string,
): Date {
  const [year, month, day] = dateValue.split('-').map(Number);
  const [hours, minutes] = timeValue.split(':').map(Number);

  return new Date(year, month - 1, day, hours, minutes);
}

function SearchPage() {
  const [values, setValues] = useState<SearchFormValues>({
    sport: '',
    date: '',
    startTime: '',
    durationMinutes: '',
  });

  const [errors, setErrors] = useState<SearchFormErrors>({});
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  // Засега показваме началното състояние.
  // Реалните резултати ще се управляват от Search API.
  const resultsState: SearchResultsState = 'idle';
  const results: SearchResultViewModel[] = [];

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

    setStatusMessage(null);
  }

  function validateForm(): SearchFormErrors {
    const validationErrors: SearchFormErrors = {};
    const now = new Date();

    const horizonEnd = new Date(
      now.getTime() + 5 * 24 * 60 * 60 * 1000,
    );

    const minimumDate = toLocalDateInputValue(now);
    const maximumDate = toLocalDateInputValue(horizonEnd);

    if (!values.sport) {
      validationErrors.sport = 'Моля, избери спорт.';
    }

    if (!values.date) {
      validationErrors.date = 'Моля, избери дата.';
    } else if (
      values.date < minimumDate ||
      values.date > maximumDate
    ) {
      validationErrors.date =
        'Датата трябва да бъде в рамките на следващите 5 дни.';
    }

    if (!values.startTime) {
      validationErrors.startTime =
        'Моля, избери начален час.';
    }

    const duration = Number(values.durationMinutes);

    const validDuration =
      values.durationMinutes.trim() !== '' &&
      Number.isInteger(duration) &&
      duration > 0;

    if (!values.durationMinutes.trim()) {
      validationErrors.durationMinutes =
        'Моля, въведи продължителност.';
    } else if (!validDuration) {
      validationErrors.durationMinutes =
        'Продължителността трябва да бъде положително цяло число в минути.';
    }

    let selectedStart: Date | null = null;

    if (
      values.date &&
      values.startTime &&
      !validationErrors.date
    ) {
      selectedStart = createLocalDateTime(
        values.date,
        values.startTime,
      );

      if (selectedStart <= now) {
        validationErrors.startTime =
          'Началният час трябва да бъде в бъдещето.';
      }
    }

    if (
      selectedStart &&
      selectedStart > now &&
      validDuration
    ) {
      const selectedEnd = new Date(
        selectedStart.getTime() + duration * 60 * 1000,
      );

      if (selectedEnd > horizonEnd) {
        validationErrors.durationMinutes =
          'Целият избран период трябва да приключва в рамките на следващите 5 дни.';
      }
    }

    return validationErrors;
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    setStatusMessage(null);

    const validationErrors = validateForm();

    setErrors(validationErrors);

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    setStatusMessage(
      'Критериите са валидни. Свързването с реалния Search API предстои след уточняване на backend договора.',
    );
  }

  function handleReset() {
    setValues({
      sport: '',
      date: '',
      startTime: '',
      durationMinutes: '',
    });

    setErrors({});
    setStatusMessage(null);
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

            {statusMessage && (
              <p className="search-form-message" role="status">
                {statusMessage}
              </p>
            )}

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
              Резултатите ще бъдат подредени според препоръките
              и наличността.
            </p>
          </div>

          <SearchResults
            state={resultsState}
            results={results}
          />
        </section>
      </div>
    </section>
  );
}

export default SearchPage;
