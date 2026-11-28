import React from 'react';
import {
  ArrowUpDown,
  Bath,
  CheckCircle2,
  Coffee,
  Compass,
  DoorOpen,
  FlaskConical,
  Info,
  MapPin,
  Navigation,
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
  onChangeFloor: (floor: string) => void;
  onSelectRoom: (room: Room) => void;
  onStop: () => void;
}

function getRoomIcon(kind: Room['kind']) {
  switch (kind) {
    case 'elevator':
      return <ArrowUpDown size={20} />;
    case 'bathroom':
      return <Bath size={20} />;
    case 'lab':
      return <FlaskConical size={20} />;
    case 'cafe':
      return <Coffee size={20} />;
    case 'desk':
      return <Info size={20} />;
    case 'exhibit':
      return <Compass size={20} />;
    case 'door':
    case 'entrance':
    default:
      return <DoorOpen size={20} />;
  }
}

export const NavScreen: React.FC<NavScreenProps> = ({
  currentFloor,
  spot,
  selectedDest,
  navState,
  alreadyHereName,
  onChangeFloor,
  onSelectRoom,
  onStop,
}) => {
  const rooms = FLOORS[currentFloor] ?? [];

  let tripClass = '';
  let tripKicker = 'Trip Status';
  let tripTitle = 'Ready to go';
  let tripDetail = 'Tap a destination below';

  if (alreadyHereName && navState === 'IDLE') {
    tripTitle = "You're already here";
    tripDetail = `At ${alreadyHereName}`;
  } else if (navState === 'NAVIGATING' && selectedDest) {
    tripClass = 'navigating';
    tripKicker = 'Heading Out';
    tripTitle = `Heading to ${selectedDest}`;
    tripDetail = 'Waiting…';
  } else if (navState === 'ARRIVED' && selectedDest) {
    tripClass = 'arrived';
    tripKicker = 'Arrived';
    tripTitle = 'You have arrived!';
    tripDetail = `At ${selectedDest}`;
  }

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
          <h2 className="section-sub-heading">Where would you like to go?</h2>
        </div>

        <div className="dest-grid">
          {rooms.map((room) => {
            const isSelected = selectedDest === room.name;
            const isHere = spot === room.name && navState === 'IDLE';
            return (
              <button
                key={room.name}
                type="button"
                disabled={navState !== 'IDLE'}
                className={`dest-tile${isSelected ? ' selected' : ''}${isHere ? ' here' : ''}`}
                onClick={() => onSelectRoom(room)}
              >
                <div className="dest-tile-top">
                  <div className="dest-icon-box">{getRoomIcon(room.kind)}</div>
                  <span
                    style={{
                      fontSize: 12,
                      fontWeight: 600,
                      color: isHere
                        ? '#047857'
                        : isSelected
                        ? '#4B6BFF'
                        : 'var(--text-muted)',
                    }}
                  >
                    {isHere ? 'Here' : isSelected ? 'Selected' : 'Go'}
                  </span>
                </div>
                <div>
                  <div className="dest-tile-name">{room.name}</div>
                  <div className="dest-tile-sub">{room.subtitle}</div>
                </div>
              </button>
            );
          })}
        </div>
      </section>

      {/* Status Row: You are here + Trip status (right above STOP) */}
      <section className="travel-status-grid" aria-label="Status">
        <div className="status-panel-card">
          <div className="status-kicker">You are here</div>
          <div className="status-title" style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <Navigation size={16} color="#4B6BFF" />
            <span>{spot ? spot : 'Hallway'}</span>
          </div>
        </div>

        <div className={`status-panel-card ${tripClass}`}>
          <div className="status-kicker">{tripKicker}</div>
          <div className="status-title" style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            {navState === 'ARRIVED' && <CheckCircle2 size={18} />}
            <span>{tripTitle}</span>
          </div>
          <div className="status-detail">{tripDetail}</div>
          {navState === 'NAVIGATING' && (
            <div className="progress-track">
              <div className="progress-fill" />
            </div>
          )}
        </div>
      </section>

      {/* Full-Width STOP Button */}
      <button type="button" className="stop-btn" onClick={onStop}>
        <span>STOP</span>
      </button>
    </div>
  );
};
