import { useEffect, useState, type FormEvent } from 'react';

import './ComplaintPage.css';

import { ApiError } from '../services/api/client';
import { getFacilities } from '../services/facilityService';
import { createReport } from '../services/reportService';

import type { FacilitySummary } from '../types/facility';

const CATEGORIES = [
  'Лошо състояние или повреда',
  'Грешно работно време',
  'Грешен адрес или местоположение',
  'Проблем с достъпа',
  'Друго',
];

const MAX_DESCRIPTION_LENGTH = 2000;

type FieldName = 'facilityId' | 'category' | 'description';

function getErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return 'Сесията ти е изтекла. Влез отново в профила си.';
    }

    return error.message;
  }

  return 'Не успяхме да се свържем със сървъра. Опитай отново.';
}

function ComplaintPage() {
  const [facilities, setFacilities] = useState<FacilitySummary[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  const [facilityId, setFacilityId] = useState('');
  const [category, setCategory] = useState('');
  const [description, setDescription] = useState('');

  const [errors, setErrors] = useState<Partial<Record<FieldName, string>>>({});
  const [submitError, setSubmitError] = useState('');
  const [isSuccess, setIsSuccess] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    let isCancelled = false;

    getFacilities()
      .then((result) => {
        if (!isCancelled) {
          setFacilities(result);
          setLoadError('');
        }
      })
      .catch((error: unknown) => {
        if (!isCancelled) {
          setLoadError(getErrorMessage(error));
        }
      })
      .finally(() => {
        if (!isCancelled) {
          setIsLoading(false);
        }
      });

    return () => {
      isCancelled = true;
    };
  }, [reloadKey]);

  function clearFeedback(field: FieldName) {
    setErrors((current) => ({ ...current, [field]: undefined }));
    setSubmitError('');
    setIsSuccess(false);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const validationErrors: Partial<Record<FieldName, string>> = {};

    if (!facilityId) {
      validationErrors.facilityId = 'Моля, избери спортен обект.';
    }

    if (!category) {
      validationErrors.category = 'Моля, избери категория.';
    }

    if (!description.trim()) {
      validationErrors.description = 'Моля, опиши проблема.';
    }

    setErrors(validationErrors);
    setSubmitError('');
    setIsSuccess(false);

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    setIsSubmitting(true);

    try {
      await createReport(facilityId, {
        category,
        description: description.trim(),
      });

      setFacilityId('');
      setCategory('');
      setDescription('');
      setIsSuccess(true);
    } catch (error) {
      setSubmitError(getErrorMessage(error));
    } finally {
      setIsSubmitting(false);
    }
  }

  function renderForm() {
    if (isLoading) {
      return <p role="status">Зареждане на спортните обекти…</p>;
    }

    if (loadError) {
      return (
        <div className="auth-form">
          <p className="form-message complaint-message--error" role="alert">
            {loadError}
          </p>
          <button
            type="button"
            className="auth-submit-button"
            onClick={() => {
              setIsLoading(true);
              setReloadKey((key) => key + 1);
            }}
          >
            Опитай отново
          </button>
        </div>
      );
    }

    if (facilities.length === 0) {
      return <p>В момента няма спортни обекти, за които да подадеш сигнал.</p>;
    }

    return (
      <form
        className="auth-form complaint-form"
        onSubmit={handleSubmit}
        noValidate
      >
        <div className="form-field">
          <label htmlFor="complaint-facility">Спортен обект</label>
          <select
            id="complaint-facility"
            value={facilityId}
            disabled={isSubmitting}
            onChange={(event) => {
              setFacilityId(event.target.value);
              clearFeedback('facilityId');
            }}
            required
            aria-invalid={Boolean(errors.facilityId)}
            aria-describedby={
              errors.facilityId ? 'complaint-facility-error' : undefined
            }
          >
            <option value="">Избери обект</option>
            {facilities.map((facility) => (
              <option key={facility.id} value={facility.id}>
                {facility.name}
              </option>
            ))}
          </select>
          {errors.facilityId && (
            <span className="form-error" id="complaint-facility-error">
              {errors.facilityId}
            </span>
          )}
        </div>

        <div className="form-field">
          <label htmlFor="complaint-category">Категория</label>
          <select
            id="complaint-category"
            value={category}
            disabled={isSubmitting}
            onChange={(event) => {
              setCategory(event.target.value);
              clearFeedback('category');
            }}
            required
            aria-invalid={Boolean(errors.category)}
            aria-describedby={
              errors.category ? 'complaint-category-error' : undefined
            }
          >
            <option value="">Избери категория</option>
            {CATEGORIES.map((option) => (
              <option key={option} value={option}>
                {option}
              </option>
            ))}
          </select>
          {errors.category && (
            <span className="form-error" id="complaint-category-error">
              {errors.category}
            </span>
          )}
        </div>

        <div className="form-field">
          <label htmlFor="complaint-description">Описание</label>
          <textarea
            id="complaint-description"
            rows={6}
            placeholder="Опиши какъв е проблемът"
            value={description}
            disabled={isSubmitting}
            maxLength={MAX_DESCRIPTION_LENGTH}
            onChange={(event) => {
              setDescription(event.target.value);
              clearFeedback('description');
            }}
            required
            aria-invalid={Boolean(errors.description)}
            aria-describedby={
              errors.description
                ? 'complaint-description-error complaint-description-count'
                : 'complaint-description-count'
            }
          />
          {errors.description && (
            <span className="form-error" id="complaint-description-error">
              {errors.description}
            </span>
          )}
          <span className="complaint-count" id="complaint-description-count">
            {description.length} / {MAX_DESCRIPTION_LENGTH} символа
          </span>
        </div>

        {submitError && (
          <p className="form-message complaint-message--error" role="alert">
            {submitError}
          </p>
        )}

        {isSuccess && (
          <p className="form-message" role="status">
            Сигналът е изпратен успешно и ще бъде прегледан от администратор.
          </p>
        )}

        <button
          type="submit"
          className="auth-submit-button"
          disabled={isSubmitting}
        >
          {isSubmitting ? 'Изпращане...' : 'Изпрати сигнала'}
        </button>
      </form>
    );
  }

  return (
    <section className="placeholder-page auth-page auth-page--form">
      <div className="auth-intro">
        <span className="eyebrow">СИГНАЛИ И ОПЛАКВАНИЯ</span>
        <h1>Подай сигнал</h1>
        <p>
          Забеляза проблем със спортен обект? Опиши го и
          администратор ще прегледа сигнала ти.
        </p>
      </div>

      <div className="auth-form-card">
        <div className="auth-card-heading">
          <h2>Нов сигнал</h2>
          <p>Всички полета са задължителни.</p>
        </div>

        {renderForm()}
      </div>
    </section>
  );
}

export default ComplaintPage;
