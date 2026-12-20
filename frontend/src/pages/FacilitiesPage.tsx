
import { useEffect, useState } from 'react';

import FacilityMap from '../components/map/FacilityMap';

import { formatOpeningHours } from '../services/openingHours';

import {
  getFacilities,
  getFacilityById,
} from '../services/facilityService';

import type {
  FacilityDetail,
  FacilityFilters,
  FacilitySummary,
  SportCode,
} from '../types/facility';

import './FacilitiesPage.css';

function FacilitiesPage() {
  const [facilities, setFacilities] = useState<FacilitySummary[]>([]);
  const [filters, setFilters] = useState<FacilityFilters>({
    sport: '',
    indoor: null,
  });

  const [selectedFacilityId, setSelectedFacilityId] = useState<string | null>(
    null,
  );

  const [selectedFacility, setSelectedFacility] =
    useState<FacilityDetail | null>(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function loadFacilities() {
      setLoading(true);
      setError(null);

      try {
        const data = await getFacilities(filters);

        if (!cancelled) {
          setFacilities(data);

          setSelectedFacilityId((current) =>
            data.some((facility) => facility.id === current)
              ? current
              : null,
          );
        }
      } catch {
        if (!cancelled) {
          setFacilities([]);
          setSelectedFacilityId(null);
          setError(
            'Не успяхме да заредим спортните обекти. Моля, опитай отново.',
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    void loadFacilities();

    return () => {
      cancelled = true;
    };
  }, [filters]);

  useEffect(() => {
    let cancelled = false;

    async function loadFacilityDetails() {
      if (!selectedFacilityId) {
        setSelectedFacility(null);
        setDetailsError(null);
        setDetailsLoading(false);
        return;
      }

      setSelectedFacility(null);
      setDetailsError(null);
      setDetailsLoading(true);

      try {
        const details = await getFacilityById(selectedFacilityId);

        if (!cancelled) {
          setSelectedFacility(details);
        }
      } catch {
        if (!cancelled) {
          setDetailsError(
            'Подробната информация за този обект не може да бъде заредена.',
          );
        }
      } finally {
        if (!cancelled) {
          setDetailsLoading(false);
        }
      }
    }

    void loadFacilityDetails();

    return () => {
      cancelled = true;
    };
  }, [selectedFacilityId]);

  function handleFacilitySelect(facility: FacilitySummary) {
    setSelectedFacilityId(facility.id);
  }

  function handleSportChange(value: string) {
    setFilters((current) => ({
      ...current,
      sport: value as SportCode | '',
    }));
  }

  function handleTypeChange(value: string) {
    setFilters((current) => ({
      ...current,
      indoor:
        value === 'indoor'
          ? true
          : value === 'outdoor'
            ? false
            : null,
    }));
  }

  return (
    <section className="facilities-page">
      <div className="facilities-heading">
        <span className="eyebrow">ОТКРИЙ СВОЕТО МЯСТО</span>

        <h1>Спортни обекти в София</h1>

        <p>
          Намери подходящо място за любимия си спорт.
          Разгледай обектите на картата или използвай филтрите,
          за да откриеш това, което търсиш.
        </p>
      </div>

      <div className="facilities-filters">
        <div className="facility-filter">
          <label htmlFor="sport-filter">Спорт</label>

          <select
            id="sport-filter"
            value={filters.sport ?? ''}
            onChange={(event) => handleSportChange(event.target.value)}
          >
            <option value="">Всички спортове</option>
            <option value="TABLE_TENNIS">Тенис на маса</option>
            <option value="MINI_FOOTBALL">Минифутбол</option>
            <option value="BASKETBALL">Баскетбол</option>
          </select>
        </div>

        <div className="facility-filter">
          <label htmlFor="type-filter">Тип на обекта</label>

          <select
            id="type-filter"
            value={
              filters.indoor === null || filters.indoor === undefined
                ? 'all'
                : filters.indoor
                  ? 'indoor'
                  : 'outdoor'
            }
            onChange={(event) => handleTypeChange(event.target.value)}
          >
            <option value="all">Всички обекти</option>
            <option value="outdoor">Открити</option>
            <option value="indoor">Закрити</option>
          </select>
        </div>

        <button
          type="button"
          className="facility-reset-button"
          onClick={() =>
            setFilters({
              sport: '',
              indoor: null,
            })
          }
        >
          Изчисти филтрите
        </button>
      </div>

      <div className="facilities-results-grid">
        <section className="facilities-list-section">
          <div className="facilities-list-heading">
            <h2>Списък със спортни обекти</h2>

            {!loading && !error && (
              <span className="facilities-count">
                {facilities.length} обекта
              </span>
            )}
          </div>

          {loading && (
            <div className="facilities-state" role="status">
              Зареждане на спортните обекти...
            </div>
          )}

          {error && (
            <div className="facilities-state facilities-state--error">
              <p>{error}</p>

              <button
                type="button"
                onClick={() =>
                  setFilters((current) => ({ ...current }))
                }
              >
                Опитай отново
              </button>
            </div>
          )}

          {!loading && !error && facilities.length === 0 && (
            <div className="facilities-state">
              <span aria-hidden="true">📍</span>
              <h3>Няма намерени обекти</h3>
              <p>
                Не открихме спортни обекти с избраните филтри.
                Опитай с други критерии.
              </p>
            </div>
          )}

          {!loading && !error && facilities.length > 0 && (
            <div className="facilities-list">
              {facilities.map((facility) => (
                <button
                  type="button"
                  key={facility.id}
                  className={`facility-card ${
                    selectedFacilityId === facility.id
                      ? 'facility-card--selected'
                      : ''
                  }`}
                  onClick={() => handleFacilitySelect(facility)}
                  aria-pressed={selectedFacilityId === facility.id}
                >
                  <span className="facility-card-top">
                    <strong>{facility.name}</strong>

                    <span className="facility-card-arrow" aria-hidden="true">
                      →
                    </span>
                  </span>

                  <span className="facility-card-address">
                    {facility.address || 'Адресът не е посочен'}
                  </span>

                  <span className="facility-card-sports">
                    {facility.sports.map((sport) => sport.name).join(' · ')}
                  </span>

                  <span className="facility-card-tags">
                    <span>
                      {facility.indoor ? 'Закрит' : 'Открит'}
                    </span>

                    <span>
                      {facility.managementType === 'PUBLIC'
                        ? 'Обществен'
                        : 'Управляван'}
                    </span>
                  </span>
                </button>
              ))}
            </div>
          )}

          {selectedFacilityId && (
            <div className="facility-details-panel">
              <h2>Информация за обекта</h2>

              {detailsLoading && (
                <p role="status">Зареждане на подробностите...</p>
              )}

              {detailsError && (
                <p className="facility-details-error">
                  {detailsError}
                </p>
              )}

              {selectedFacility && (
                <>
                  <h3>{selectedFacility.name}</h3>

                  <dl className="facility-details-list">
                    <div>
                      <dt>Адрес</dt>
                      <dd>
                        {selectedFacility.address || 'Не е посочен'}
                      </dd>
                    </div>

                    <div>
                      <dt>Спортове</dt>
                      <dd>
                        {selectedFacility.sports
                          .map((sport) => sport.name)
                          .join(', ')}
                      </dd>
                    </div>

                    <div>
                      <dt>Настилка</dt>
                      <dd>
                        {selectedFacility.surface || 'Не е посочена'}
                      </dd>
                    </div>

                    <div>
                      <dt>Работно време</dt>
                      <dd>
                        {selectedFacility.openingHours
                          ? formatOpeningHours(selectedFacility.openingHours)
                          : 'Не е посочено'}
                      </dd>
                    </div>

                    <div>
                      <dt>Тип на обекта</dt>
                      <dd>
                        {selectedFacility.indoor ? 'Закрит' : 'Открит'}
                      </dd>
                    </div>

                    <div>
                      <dt>Режим на управление</dt>
                      <dd>
                        {selectedFacility.managementType === 'PUBLIC'
                          ? 'Обществен'
                          : 'Управляван'}
                      </dd>
                    </div>

                    <div>
                      <dt>Оперативен статус</dt>
                      <dd>{selectedFacility.maintenanceStatus}</dd>
                    </div>
                  </dl>
                </>
              )}
            </div>
          )}
        </section>

        <FacilityMap
          facilities={facilities}
          selectedFacilityId={selectedFacilityId}
          onSelect={handleFacilitySelect}
        />
      </div>
    </section>
  );
}

export default FacilitiesPage;
