import React from 'react';
import { ChevronRight, Phone, UserPlus, Zap } from 'lucide-react';
import {
  BatteryTelemetry,
  formatDriveCharge,
  formatDriveVoltage,
  hasValidDriveSoc,
  NavState,
  PageId,
  UserProfile,
} from '../data/floors';

interface HomeScreenProps {
  currentFloor: string;
  spot: string | null;
  navState: NavState;
  selectedDest: string | null;
  profile: UserProfile;
  battery: BatteryTelemetry;
  onNavigateTab: (page: PageId) => void;
}

export const HomeScreen: React.FC<HomeScreenProps> = ({
  currentFloor,
  spot,
  navState,
  selectedDest,
  profile,
  battery,
  onNavigateTab,
}) => {
  const socValid = hasValidDriveSoc(battery);
  const chargeText = formatDriveCharge(battery, '--');
  const voltsText = formatDriveVoltage(battery, '-- V');

  const ringRadius = 18;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = socValid
    ? ringCircumference * (1 - battery.driveSocPercent / 100)
    : ringCircumference;

  const locationSummary =
    navState === 'NAVIGATING' && selectedDest
      ? `Heading to ${selectedDest}`
      : spot
      ? `At ${spot}`
      : 'Hallway';

  const hasContact = Boolean(
    profile.emergencyContactName.trim() || profile.emergencyContactPhone.trim()
  );

  return (
    <div className="home-layout">
      {/* Section 1: Dominant Ready to Go? Card */}
      <section>
        <div className="section-header-row">
          <h1 className="section-heading">Ready to Go?</h1>
        </div>

        <button
          type="button"
          className="ready-card ready-card--hero"
          onClick={() => onNavigateTab('NAV')}
        >
          <div className="ready-card-body">
            <h2 className="ready-card-title">
              {navState === 'NAVIGATING' && selectedDest
                ? `Navigating to ${selectedDest}`
                : 'Tap to choose a destination'}
            </h2>
            <div className="ready-card-meta">
              {currentFloor} · {locationSummary}
            </div>
          </div>

          <svg
            width="104"
            height="70"
            viewBox="0 0 104 68"
            fill="none"
            aria-hidden="true"
            style={{ flexShrink: 0 }}
          >
            <path
              d="M6 16 L32 8 L58 18 L84 10 L84 54 L58 62 L32 52 L6 60 Z"
              fill="#EDF1FF"
              stroke="#4B6BFF"
              strokeWidth="2"
              strokeLinejoin="round"
            />
            <line x1="32" y1="8" x2="32" y2="52" stroke="#4B6BFF" strokeWidth="1.5" strokeDasharray="3 3" />
            <line x1="58" y1="18" x2="58" y2="62" stroke="#4B6BFF" strokeWidth="1.5" strokeDasharray="3 3" />
            <path
              d="M72 34 C65 26, 65 16, 72 16 C79 16, 79 26, 72 34 Z"
              fill="#4B6BFF"
            />
            <circle cx="72" cy="22" r="2.5" fill="#FFFFFF" />
          </svg>
        </button>
      </section>

      {/* Section 2: Compressed Battery Summary (reads from shared BatteryTelemetry) */}
      <section>
        <div className="section-header-row">
          <h2 className="section-sub-heading">Battery Summary</h2>
          <button
            type="button"
            className="link-btn"
            onClick={() => onNavigateTab('BATTERY')}
          >
            See more
            <ChevronRight size={16} />
          </button>
        </div>

        <div className="summary-grid-2">
          <div className="metric-card metric-card--compact">
            <div className="metric-compact-info">
              <div className="metric-label">Drive Battery</div>
              <div className="metric-value-md tabular-nums">{chargeText}</div>
              <div className="metric-sub-compact">
                {battery.simulated
                  ? 'Simulated · Unvalidated'
                  : battery.controllerConnected
                  ? 'Drive estimate'
                  : 'Unavailable'}
              </div>
            </div>
            <svg width="44" height="44" viewBox="0 0 48 48" aria-hidden="true" style={{ flexShrink: 0 }}>
              <circle
                cx="24"
                cy="24"
                r={ringRadius}
                fill="none"
                stroke="#E4EAF3"
                strokeWidth="5"
              />
              {socValid && (
                <circle
                  cx="24"
                  cy="24"
                  r={ringRadius}
                  fill="none"
                  stroke="#10B981"
                  strokeWidth="5"
                  strokeLinecap="round"
                  strokeDasharray={ringCircumference}
                  strokeDashoffset={ringOffset}
                  transform="rotate(-90 24 24)"
                />
              )}
            </svg>
          </div>

          <div className="metric-card metric-card--compact">
            <div className="metric-compact-info">
              <div className="metric-label">Drive Voltage</div>
              <div className="metric-value-md tabular-nums">{voltsText}</div>
              <div className="metric-sub-compact">
                {battery.simulated
                  ? 'Simulated (Test)'
                  : battery.controllerConnected
                  ? '24V LiFePO4 pack'
                  : 'ESP32 disconnected'}
              </div>
            </div>
            <div className="metric-icon-badge">
              <Zap size={18} />
            </div>
          </div>
        </div>
      </section>

      {/* Section 3: Emergency Contact at the Bottom */}
      <section className="home-contact-section">
        <div className="section-header-row">
          <h2 className="section-sub-heading">Emergency Contact</h2>
        </div>

        <button
          type="button"
          className="contact-card"
          onClick={() => onNavigateTab('SETTINGS')}
        >
          <div className="contact-card-left">
            <div className={`contact-icon-box${hasContact ? ' configured' : ''}`}>
              {hasContact ? <Phone size={20} /> : <UserPlus size={20} />}
            </div>
            <div>
              <div className="contact-card-name">
                {profile.emergencyContactName.trim() || 'No emergency contact set'}
              </div>
              <div className="contact-card-phone tabular-nums">
                {profile.emergencyContactPhone.trim() || 'Tap to add contact info in Settings'}
              </div>
            </div>
          </div>
          <ChevronRight size={18} color="#76849E" />
        </button>
      </section>
    </div>
  );
};
