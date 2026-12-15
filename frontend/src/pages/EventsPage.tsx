
import { useEffect, useState } from 'react';
import { Link } from 'react-router';

import CommunityEventForm, {
  type CommunityEventFormValues,
} from '../components/events/CommunityEventForm';

import CommunityEventInviteShare from '../components/events/CommunityEventInviteShare';

import { getFacilities } from '../services/facilityService';
import { createCommunityEvent } from '../services/communityEventService';
import { ApiError } from '../services/api/client';
import { useAuth } from '../services/useAuth';

import type { FacilitySummary } from '../types/facility';

import './EventsPage.css';

function EventsPage() {
  const { account, isAuthenticated } = useAuth();

  const [facilities, setFacilities] = useState<FacilitySummary[]>([]);
  const [selectedFacilityId, setSelectedFacilityId] = useState('');

  const [isLoading, setIsLoading] = useState(true);
  const [loadingError, setLoadingError] = useState<string | null>(null);

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);
  const [inviteUrl, setInviteUrl] = useState<string | null>(null);

  const canCreateEvent =
    isAuthenticated && account?.role === 'PLAYER';

  const selectedFacility =
    facilities.find(
      (facility) => facility.id === selectedFacilityId,
    ) ?? null;

  useEffect(() => {
    let cancelled = false;

    async function loadPublicFacilities() {
      setIsLoading(true);
      setLoadingError(null);

      try {
        const data = await getFacilities();
        const publicFacilities = data.filter(
          (facility) =>
            facility.managementType === 'PUBLIC',
        );

        if (!cancelled) {
          setFacilities(publicFacilities);
          setSelectedFacilityId(
            publicFacilities[0]?.id ?? '',
          );
        }
      } catch {
        if (!cancelled) {
          setFacilities([]);
          setLoadingError(
            'Не успяхме да заредим обществените спортни обекти. Опитай отново.',
          );
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false);
        }
      }
    }

    void loadPublicFacilities();

    return () => {
      cancelled = true;
    };
  }, []);

  async function handleCreateEvent(
    values: CommunityEventFormValues,
  ) {
    setIsSubmitting(true);
    setCreateError(null);
    setInviteUrl(null);

    try {
      const response = await createCommunityEvent(values);

      const publicInviteUrl =
        `${window.location.origin}/invite/` +
        encodeURIComponent(response.inviteToken);

      setInviteUrl(publicInviteUrl);
    } catch (error) {
      if (error instanceof ApiError) {
        setCreateError(error.message);
      } else {
        setCreateError(
          'Не успяхме да създадем спортното събитие. Провери връзката със сървъра и опитай отново.',
        );
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <section className="events-page">
      <div className="events-page-heading">
        <span className="eyebrow">
          СПОРТЪТ СЪБИРА ХОРА
        </span>

        <h1>Създай спортна среща</h1>

        <p>
          Организирай групова спортна активност на обществен
          терен и покани приятелите си чрез уникален линк.
          Спортувайте заедно!
        </p>
      </div>

      <div className="events-page-content">
        {!isAuthenticated && (
          <div className="events-page-notice">
            <h2>Влез в SportSpot, за да създадеш събитие</h2>

            <p>
              Необходим е потребителски профил, за да
              организираш и споделяш спортна среща.
            </p>

            <Link
              to="/login"
              className="events-page-login-link"
            >
              Вход в SportSpot
            </Link>
          </div>
        )}

        {isAuthenticated && account?.role !== 'PLAYER' && (
          <div className="events-page-notice">
            <h2>Функцията е достъпна за Player профили</h2>

            <p>
              Само автентикирани потребители с роля Player
              могат да създават общностни спортни събития.
            </p>
          </div>
        )}

        {canCreateEvent && (
          <>
            {isLoading && (
              <div className="events-page-state" role="status">
                Зареждане на обществените спортни обекти...
              </div>
            )}

            {loadingError && (
              <div
                className="events-page-state events-page-state--error"
                role="alert"
              >
                <p>{loadingError}</p>

                <button
                  type="button"
                  onClick={() => window.location.reload()}
                >
                  Опитай отново
                </button>
              </div>
            )}

            {!isLoading && !loadingError && facilities.length === 0 && (
              <div className="events-page-notice">
                <h2>Няма налични обществени терени</h2>

                <p>
                  В момента не откриваме активни обществени
                  спортни обекти, за които можеш да създадеш
                  групово събитие.
                </p>

                <Link
                  to="/facilities"
                  className="events-page-login-link"
                >
                  Разгледай спортните обекти
                </Link>
              </div>
            )}

            {!isLoading && !loadingError && facilities.length > 0 && (
              <>
                <div className="events-page-facility-selector">
                  <label htmlFor="community-event-facility">
                    Избери обществен спортен терен
                  </label>

                  <select
                    id="community-event-facility"
                    value={selectedFacilityId}
                    onChange={(event) => {
                      setSelectedFacilityId(event.target.value);
                      setInviteUrl(null);
                      setCreateError(null);
                    }}
                  >
                    {facilities.map((facility) => (
                      <option
                        key={facility.id}
                        value={facility.id}
                      >
                        {facility.name}
                        {facility.address
                          ? ` — ${facility.address}`
                          : ''}
                      </option>
                    ))}
                  </select>
                </div>

                {selectedFacility && (
                  <CommunityEventForm
                    key={selectedFacility.id}
                    facility={selectedFacility}
                    onCreate={handleCreateEvent}
                    isSubmitting={isSubmitting}
                    errorMessage={createError}
                  />
                )}

                {inviteUrl && (
                  <div className="events-page-success">
                    <div className="events-page-success-heading">
                      <span aria-hidden="true">✓</span>

                      <h2>Събитието е създадено успешно!</h2>
                    </div>

                    <p>
                      Изпрати следния линк на приятелите си,
                      за да могат да разгледат подробностите
                      за спортната среща.
                    </p>

                    <CommunityEventInviteShare
                      inviteUrl={inviteUrl}
                    />
                  </div>
                )}
              </>
            )}
          </>
        )}
      </div>
    </section>
  );
}

export default EventsPage;
