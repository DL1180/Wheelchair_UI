import React from 'react';
import {
  Armchair,
  ArrowUpDown,
  Bath,
  DoorOpen,
  FlaskConical,
  Info,
  MapPin,
  MoveRight,
  Presentation,
} from 'lucide-react';
import {
  FLOOR_NAMES,
  FLOORS,
  NavState,
  Room,
} from '../data/floors';

interface NavScreenProps {
  currentFloor: string;
  spot: string | null;
  selectedDest: string | null;
  navState: NavState;
  alreadyHereName: string | null;
  stopPressed: boolean;
  onChangeFloor: (floor: string) => void;
  onSelectRoom: (room: Room) => void;
  onStop: () => void;
}

function getRoomIcon(kind: Room['kind']) {
  switch (kind) {
    case 'elevator':
      return <ArrowUpDown size={32} />;
    case 'bathroom':
      return <Bath size={32} />;
    case 'lab':
      return <FlaskConical size={32} />;
    case 'hallway':
      return <MoveRight size={32} />;
    case 'desk':
      return <Info size={32} />;
    case 'lecture':
      return <Presentation size={32} />;
    case 'common':
      return <Armchair size={32} />;
    case 'door':
    case 'entrance':
    default:
      return <DoorOpen size={32} />;
  }
}

export const NavScreen: React.FC<NavScreenProps> = ({
  currentFloor,
  spot,
  selectedDest,
  navState,
  stopPressed,
  onChangeFloor,
  onSelectRoom,
  onStop,
}) => {
  const rooms = FLOORS[currentFloor] ?? [];

  return (
    <div className="travel-layout">
      {/* Larger, Prominent Site Location Section (Map removed) */}
      <section className="site-location-card" aria-label="Site Location">
        <div className="site-location-header">
          <div className="site-location-title">
            <MapPin size={20} color="#4B6BFF" />
            <span>Site Location</span>
          </div>
          <span style={{ fontSize: 13, fontWeight: 600, color: 'var(--text-muted)' }}>
            {navState === 'NAVIGATING' ? 'Locked during trip' : currentFloor}
          </span>
        </div>

        <div className="floor-switcher-lg" role="tablist" aria-label="Floor selection">
          {FLOOR_NAMES.map((floor) => (
            <button
              key={floor}
              type="button"
              role="tab"
              aria-selected={currentFloor === floor}
              disabled={navState === 'NAVIGATING'}
              className={`floor-btn-lg${currentFloor === floor ? ' active' : ''}`}
              onClick={() => onChangeFloor(floor)}
            >
              {floor}
            </button>
          ))}
        </div>
      </section>

      {/* Destination Grid */}
      <section className="dest-section">
        <div className="section-header-row" style={{ marginBottom: 0 }}>
          <h2 className="section-sub-heading">{stopPressed ? 'Dismiss STOP to continue' : 'Where would you like to go?'}</h2>
        </div>

        <div className="dest-grid">
          {rooms.map((room) => {
            const isSelected = selectedDest === room.name;
            const isHere = spot === room.name && navState === 'IDLE';
            return (
              <button
                key={room.name}
                type="button"
                disabled={stopPressed || navState !== 'IDLE'}
                className={`dest-tile${isSelected ? ' selected' : ''}${isHere ? ' here' : ''}`}
                onClick={() => onSelectRoom(room)}
              >
                <span
                  className="dest-tile-badge"
                  style={{
                    color: isHere
                      ? '#047857'
                      : isSelected
                      ? '#4B6BFF'
                      : 'var(--text-muted)',
                  }}
                >
                  {stopPressed ? 'Locked' : isHere ? 'Here' : isSelected ? 'Selected' : 'Go'}
                </span>
                <div className="dest-icon-box">
                  {room.imageUrl ? (
                    <img src={room.imageUrl} alt={room.name} />
                  ) : (
                    getRoomIcon(room.kind)
                  )}
                </div>
                <div className="dest-tile-name">{room.name}</div>
              </button>
            );
          })}
        </div>
      </section>

      {/* Preserved whitespace above STOP */}
      <div style={{ height: 44, flexShrink: 0 }} aria-hidden="true" />

      {/* Full-Width STOP Button */}
      <button type="button" className="stop-btn" onClick={onStop}>
        <span>STOP</span>
      </button>
    </div>
  );
};
