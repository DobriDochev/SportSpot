import './OpeningHoursEditor.css';

import { DAYS } from '../../services/openingHours';

import type { DayHours, WeekHours } from '../../services/openingHours';
import type { DayOfWeek } from '../../types/facility';

interface OpeningHoursEditorProps {
  value: WeekHours;
  disabled: boolean;
  onChange: (value: WeekHours) => void;
}

function OpeningHoursEditor({
  value,
  disabled,
  onChange,
}: OpeningHoursEditorProps) {
  function changeDay(day: DayOfWeek, change: Partial<DayHours>) {
    onChange({ ...value, [day]: { ...value[day], ...change } });
  }

  function copyMondayToAllDays() {
    onChange(
      Object.fromEntries(
        DAYS.map((day) => [day.value, value.MONDAY]),
      ) as WeekHours,
    );
  }

  return (
    <fieldset className="opening-hours-editor" disabled={disabled}>
      <legend>Работно време</legend>

      {DAYS.map(({ value: day, label }) => (
        <div key={day} className="opening-hours-day">
          <label>
            <input
              type="checkbox"
              checked={value[day].isOpen}
              onChange={(event) =>
                changeDay(day, { isOpen: event.target.checked })
              }
            />
            {label}
          </label>

          {value[day].isOpen ? (
            <span className="opening-hours-times">
              <input
                type="time"
                aria-label={`${label}, отваря в`}
                value={value[day].opensAt}
                onChange={(event) =>
                  changeDay(day, { opensAt: event.target.value })
                }
              />
              <span aria-hidden="true">–</span>
              <input
                type="time"
                aria-label={`${label}, затваря в`}
                value={value[day].closesAt}
                onChange={(event) =>
                  changeDay(day, { closesAt: event.target.value })
                }
              />
            </span>
          ) : (
            <span className="opening-hours-closed">Затворено</span>
          )}
        </div>
      ))}

      <button
        type="button"
        className="admin-secondary-button"
        onClick={copyMondayToAllDays}
      >
        Копирай понеделник за всички дни
      </button>
    </fieldset>
  );
}

export default OpeningHoursEditor;
