
export type SportCode =
  | 'TABLE_TENNIS'
  | 'MINI_FOOTBALL'
  | 'BASKETBALL';

export interface SearchFormValues {
  sport: SportCode | '';
  date: string;
  startTime: string;
  durationMinutes: string;
}

export type SearchFormErrors = Partial<
  Record<keyof SearchFormValues, string>
>;

export function toLocalDateInputValue(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');

  return `${year}-${month}-${day}`;
}

export function createLocalDateTime(
  dateValue: string,
  timeValue: string,
): Date {
  const [year, month, day] = dateValue.split('-').map(Number);
  const [hours, minutes] = timeValue.split(':').map(Number);

  return new Date(year, month - 1, day, hours, minutes);
}

export function validateSearchForm(
  values: SearchFormValues,
  now: Date = new Date(),
): SearchFormErrors {
  const errors: SearchFormErrors = {};

  const horizonEnd = new Date(
    now.getTime() + 5 * 24 * 60 * 60 * 1000,
  );

  const minimumDate = toLocalDateInputValue(now);
  const maximumDate = toLocalDateInputValue(horizonEnd);

  if (!values.sport) {
    errors.sport = 'Моля, избери спорт.';
  }

  if (!values.date) {
    errors.date = 'Моля, избери дата.';
  } else if (
    values.date < minimumDate ||
    values.date > maximumDate
  ) {
    errors.date =
      'Датата трябва да бъде в рамките на следващите 5 дни.';
  }

  if (!values.startTime) {
    errors.startTime = 'Моля, избери начален час.';
  }

  const duration = Number(values.durationMinutes);

    const validDuration =
      values.durationMinutes.trim() !== '' &&
      Number.isInteger(duration) &&
      duration >= 30 &&
      duration <= 480;

  if (!values.durationMinutes.trim()) {
    errors.durationMinutes = 'Моля, въведи продължителност.';
  } else if (!validDuration) {
    errors.durationMinutes =
      'Продължителността трябва да бъде цяло число между 30 и 480 минути.';
  }

  let selectedStart: Date | null = null;

  if (values.date && values.startTime && !errors.date) {
    selectedStart = createLocalDateTime(
      values.date,
      values.startTime,
    );

    if (selectedStart <= now) {
      errors.startTime =
        'Началният час трябва да бъде в бъдещето.';
    }
  }

  if (selectedStart && selectedStart > now && validDuration) {
    const selectedEnd = new Date(
      selectedStart.getTime() + duration * 60 * 1000,
    );

    if (selectedEnd > horizonEnd) {
      errors.durationMinutes =
        'Целият избран период трябва да приключва в рамките на следващите 5 дни.';
    }
  }

  return errors;
}
