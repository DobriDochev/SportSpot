import type { DayOfWeek, OpeningHoursByDay } from '../types/facility';

export interface DayHours {
  isOpen: boolean;
  opensAt: string;
  closesAt: string;
}

export type WeekHours = Record<DayOfWeek, DayHours>;

export const DAYS: { value: DayOfWeek; label: string }[] = [
  { value: 'MONDAY', label: 'Понеделник' },
  { value: 'TUESDAY', label: 'Вторник' },
  { value: 'WEDNESDAY', label: 'Сряда' },
  { value: 'THURSDAY', label: 'Четвъртък' },
  { value: 'FRIDAY', label: 'Петък' },
  { value: 'SATURDAY', label: 'Събота' },
  { value: 'SUNDAY', label: 'Неделя' },
];

// The backend assumes these hours when a facility has none.
const DEFAULT_HOURS = { opensAt: '08:00', closesAt: '22:00' };

export function toWeekHours(hours: OpeningHoursByDay): WeekHours {
  const isUnspecified = Object.keys(hours).length === 0;

  return Object.fromEntries(
    DAYS.map(({ value }): [DayOfWeek, DayHours] => {
      const text = hours[value];

      if (!text || text === 'CLOSED') {
        return [value, { isOpen: isUnspecified, ...DEFAULT_HOURS }];
      }

      const [opensAt, closesAt] = text.split('-');
      return [value, { isOpen: true, opensAt, closesAt }];
    }),
  ) as WeekHours;
}

export function toOpeningHoursByDay(week: WeekHours): OpeningHoursByDay {
  return Object.fromEntries(
    DAYS.map(({ value }) => {
      const { isOpen, opensAt, closesAt } = week[value];
      return [value, isOpen ? `${opensAt}-${closesAt}` : 'CLOSED'];
    }),
  );
}

export function validateWeekHours(week: WeekHours): string | null {
  for (const { value, label } of DAYS) {
    const { isOpen, opensAt, closesAt } = week[value];

    if (!isOpen) {
      continue;
    }

    if (!opensAt || !closesAt) {
      return `${label}: посочи начален и краен час.`;
    }

    // 00:00 means midnight at the end of the day.
    if (opensAt >= closesAt && closesAt !== '00:00') {
      return `${label}: началният час трябва да е преди крайния.`;
    }
  }

  return null;
}

export function formatOpeningHours(text: string): string {
  return DAYS.reduce(
    (result, { value, label }) => result.replace(value, label),
    text,
  ).replaceAll('CLOSED', 'затворено');
}
