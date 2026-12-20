
import { describe, expect, it } from 'vitest';

import {
  toLocalDateInputValue,
  validateSearchForm,
} from './searchValidation';

import type { SearchFormValues } from './searchValidation';

// Фиксирана дата, за да бъдат тестовете предвидими.
const now = new Date(2026, 11, 15, 12, 0);

const validValues: SearchFormValues = {
  sport: 'TABLE_TENNIS',
  date: '2026-12-16',
  startTime: '18:00',
  durationMinutes: '60',
};

describe('validateSearchForm', () => {
  it('accepts valid search criteria', () => {
    expect(validateSearchForm(validValues, now)).toEqual({});
  });

  it('requires all mandatory fields', () => {
    const emptyValues: SearchFormValues = {
      sport: '',
      date: '',
      startTime: '',
      durationMinutes: '',
    };

    expect(validateSearchForm(emptyValues, now)).toEqual({
      sport: 'Моля, избери спорт.',
      date: 'Моля, избери дата.',
      startTime: 'Моля, избери начален час.',
      durationMinutes: 'Моля, въведи продължителност.',
    });
  });

  it('rejects a date in the past', () => {
    const values = {
      ...validValues,
      date: '2026-12-14',
    };

    expect(validateSearchForm(values, now).date).toBe(
      'Датата трябва да бъде в рамките на следващите 5 дни.',
    );
  });

  it('rejects a date beyond the five-day horizon', () => {
    const values = {
      ...validValues,
      date: '2026-12-21',
    };

    expect(validateSearchForm(values, now).date).toBe(
      'Датата трябва да бъде в рамките на следващите 5 дни.',
    );
  });

  it('rejects a start time in the past', () => {
    const values = {
      ...validValues,
      date: '2026-12-15',
      startTime: '11:59',
    };

    expect(validateSearchForm(values, now).startTime).toBe(
      'Началният час трябва да бъде в бъдещето.',
    );
  });

  it.each(['0', '-30', '1.5', '29', '481'])(
    'rejects invalid duration: %s minutes',
    (durationMinutes) => {
      const values = {
        ...validValues,
        durationMinutes,
      };

      expect(
        validateSearchForm(values, now).durationMinutes,
      ).toBe(
        'Продължителността трябва да бъде цяло число между 30 и 480 минути.',
      );
    },
  );

it.each(['30', '480'])(
  'accepts valid duration: %s minutes',
  (durationMinutes) => {
    const values = {
      ...validValues,
      durationMinutes,
    };

    expect(validateSearchForm(values, now)).toEqual({});
  },
);

  it('rejects a duration that exceeds the five-day horizon', () => {
    const values = {
      ...validValues,
      date: '2026-12-20',
      startTime: '11:30',
      durationMinutes: '60',
    };

    expect(
      validateSearchForm(values, now).durationMinutes,
    ).toBe(
      'Целият избран период трябва да приключва в рамките на следващите 5 дни.',
    );
  });

  it('accepts a session ending exactly at the five-day limit', () => {
    const values = {
      ...validValues,
      date: '2026-12-20',
      startTime: '11:00',
      durationMinutes: '60',
    };

    expect(validateSearchForm(values, now)).toEqual({});
  });
});

describe('toLocalDateInputValue', () => {
  it('formats dates using YYYY-MM-DD', () => {
    expect(
      toLocalDateInputValue(new Date(2026, 0, 5)),
    ).toBe('2026-01-05');
  });
});
