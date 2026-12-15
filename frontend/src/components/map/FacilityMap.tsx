
import { useEffect, useState } from 'react';

import { Icon } from 'leaflet';
import {
  MapContainer,
  Marker,
  Popup,
  TileLayer,
} from 'react-leaflet';

import 'leaflet/dist/leaflet.css';

import markerIcon from 'leaflet/dist/images/marker-icon.png';
import markerIconRetina from 'leaflet/dist/images/marker-icon-2x.png';
import markerShadow from 'leaflet/dist/images/marker-shadow.png';

import type { FacilitySummary } from '../../types/facility';

import './FacilityMap.css';

const sofiaCenter: [number, number] = [42.6977, 23.3219];

const TILE_LOADING_TIMEOUT_MS = 10_000;

function createFacilityMarkerIcon(className: string) {
  return new Icon({
    iconUrl: markerIcon,
    iconRetinaUrl: markerIconRetina,
    shadowUrl: markerShadow,
    iconSize: [25, 41],
    iconAnchor: [12, 41],
    popupAnchor: [1, -34],
    shadowSize: [41, 41],
    className,
  });
}

const facilityMarkerIcon = createFacilityMarkerIcon(
  'facility-marker-icon',
);

const selectedFacilityMarkerIcon = createFacilityMarkerIcon(
  'facility-marker-icon facility-marker-icon--selected',
);

interface FacilityMapProps {
  facilities: FacilitySummary[];
  selectedFacilityId: string | null;
  onSelect: (facility: FacilitySummary) => void;
}

function FacilityMap({
  facilities,
  selectedFacilityId,
  onSelect,
}: FacilityMapProps) {
  const [tileError, setTileError] = useState(false);
  const [tileLoading, setTileLoading] = useState(true);

  useEffect(() => {
    if (!tileLoading || tileError) {
      return;
    }

    const timeoutId = window.setTimeout(() => {
      setTileError(true);
      setTileLoading(false);
    }, TILE_LOADING_TIMEOUT_MS);

    return () => {
      window.clearTimeout(timeoutId);
    };
  }, [tileLoading, tileError]);

  return (
    <section className="facility-map-section">
      <div className="facility-map-heading">
        <h2>Карта на спортните обекти</h2>
        <p>
          Избери маркер, за да разгледаш съответния спортен обект.
        </p>
      </div>

      <div className="facility-map-frame">
        <MapContainer
          center={sofiaCenter}
          zoom={12}
          scrollWheelZoom
          className="facility-map"
        >
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
            url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
            eventHandlers={{
              loading: () => {
                setTileLoading(true);
                setTileError(false);
              },
              load: () => {
                setTileLoading(false);
              },
              tileerror: () => {
                setTileError(true);
                setTileLoading(false);
              },
            }}
          />

          {facilities.map((facility) => (
            <Marker
              key={facility.id}
              position={[facility.latitude, facility.longitude]}
              icon={
                facility.id === selectedFacilityId
                  ? selectedFacilityMarkerIcon
                  : facilityMarkerIcon
              }
              zIndexOffset={
                facility.id === selectedFacilityId ? 1000 : 0
              }
              eventHandlers={{
                click: () => onSelect(facility),
              }}
            >
              <Popup>
                <div className="facility-map-popup">
                  <strong>{facility.name}</strong>

                  <p>{facility.address}</p>

                  <span>
                    {facility.indoor
                      ? 'Закрит обект'
                      : 'Открит обект'}
                  </span>
                </div>
              </Popup>
            </Marker>
          ))}
        </MapContainer>

        {tileError && (
          <div className="facility-map-error" role="status">
            Картографските плочки не могат да бъдат заредени.
            Списъкът със спортни обекти остава достъпен.
          </div>
        )}
      </div>

      <div className="facility-map-attribution">
        <a
          href="https://www.openstreetmap.org/copyright"
          target="_blank"
          rel="noreferrer"
        >
          © OpenStreetMap contributors
        </a>

        {' · '}

        <a
          href="https://www.openstreetmap.org/fixthemap"
          target="_blank"
          rel="noreferrer"
        >
          Докладвай проблем с картата
        </a>
      </div>
    </section>
  );
}

export default FacilityMap;
