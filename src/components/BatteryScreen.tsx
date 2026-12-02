import React from 'react';
import { BatteryCharging, Cpu, PlugZap, Zap } from 'lucide-react';
import {
  BatteryTelemetry,
  formatDriveCharge,
  formatDriveVoltage,
  formatLogicChargingStatus,
  formatLogicVoltage,
  hasValidDriveSoc,
} from '../data/floors';

interface BatteryScreenProps {
  battery: BatteryTelemetry;
  onToggleSimulation: () => void;
}

export const BatteryScreen: React.FC<BatteryScreenProps> = ({
  battery,
  onToggleSimulation,
}) => {
  const socValid = hasValidDriveSoc(battery);
  const chargeText = formatDriveCharge(battery, 'Unavailable');
  const driveVoltsText = formatDriveVoltage(battery, 'Unavailable');
  const logicVoltsText = formatLogicVoltage(battery, 'Unavailable');
  const logicChargingText = formatLogicChargingStatus(battery);

  const ringRadius = 22;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = socValid
    ? ringCircumference * (1 - battery.driveSocPercent / 100)
    : ringCircumference;

  return (
    <div>
      <div className="section-header-row">
        <h1 className="section-heading">Battery Information</h1>
        <button
          type="button"
          className="link-btn"
          style={{ fontSize: 12 }}
          onClick={onToggleSimulation}
        >
          {battery.simulated ? 'Test Simulation: On' : 'Test Simulation: Off'}
        </button>
      </div>

      {/* ESP32 Telemetry & Connection Banner */}
      <div
        className={`battery-status-banner${
          battery.simulated
            ? ' simulated'
            : battery.controllerConnected && battery.voltagesValid
            ? ' connected'
            : ''
        }`}
      >
        <div className="battery-banner-title">
          {battery.simulated
            ? 'SIMULATED TEST DATA (Not live ESP32)'
            : battery.controllerConnected && battery.voltagesValid
            ? 'ESP32 Controller Connected'
            : battery.controllerConnected
            ? 'ESP32 Connected · Telemetry Stale'
            : 'ESP32 Controller Disconnected'}
        </div>
        <div className="battery-banner-sub">
          {battery.simulated
            ? 'Showing mock ADS1115 mV & charger flags for UI testing'
            : battery.controllerConnected && battery.voltagesValid
            ? 'Live ADS1115 & MCP73871 telemetry valid'
            : 'Live battery measurements unavailable'}
        </div>
      </div>

      {/* Section 1: Drive Battery (24V LiFePO4 Pack) */}
      <div className="section-header-row" style={{ marginTop: 16 }}>
        <h2 className="section-sub-heading">Drive Battery (24V Pack)</h2>
      </div>

      <div className="battery-grid-2x2">
        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              Estimated Battery Charge
            </span>
            <BatteryCharging size={20} color={socValid ? '#10B981' : '#76849E'} />
          </div>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
            <div>
              <div className="metric-value-md tabular-nums">{chargeText}</div>
              <div className="metric-sub">
                {battery.simulated
                  ? 'Simulated · SoC unvalidated'
                  : socValid
                  ? 'Validated drive estimate'
                  : 'Waiting for validated SoC'}
              </div>
            </div>
            <svg width="52" height="52" viewBox="0 0 60 60" aria-hidden="true" style={{ flexShrink: 0 }}>
              <circle cx="30" cy="30" r={ringRadius} fill="none" stroke="#E4EAF3" strokeWidth="6" />
              {socValid && (
                <circle
                  cx="30"
                  cy="30"
                  r={ringRadius}
                  fill="none"
                  stroke="#10B981"
                  strokeWidth="6"
                  strokeLinecap="round"
                  strokeDasharray={ringCircumference}
                  strokeDashoffset={ringOffset}
                  transform="rotate(-90 30 30)"
                />
              )}
            </svg>
          </div>
        </div>

        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              Drive Pack Voltage
            </span>
            <Zap size={20} color="#4B6BFF" />
          </div>
          <div>
            <div className="metric-value-md tabular-nums">{driveVoltsText}</div>
            <div className="metric-sub">
              {battery.simulated
                ? 'Simulated 24V pack (mV/1000)'
                : '24V LiFePO4 pack · ADS1115'}
            </div>
          </div>
        </div>
      </div>

      {/* Section 2: Logic Battery (Separate Cell Supply) */}
      <div className="section-header-row" style={{ marginTop: 18 }}>
        <h2 className="section-sub-heading">Logic Battery (Cell Supply)</h2>
      </div>

      <div className="battery-grid-2x2">
        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              Logic Cell Voltage
            </span>
            <Cpu size={20} color="#4B6BFF" />
          </div>
          <div>
            <div className="metric-value-md tabular-nums">{logicVoltsText}</div>
            <div className="metric-sub">
              {battery.simulated
                ? 'Simulated cell (not 5V rail)'
                : 'Cell voltage (not 5V rail)'}
            </div>
          </div>
        </div>

        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              Charging Status
            </span>
            <PlugZap size={20} color="#4B6BFF" />
          </div>
          <div>
            <div className="metric-value-md">{logicChargingText}</div>
            <div className="metric-sub">
              {battery.simulated
                ? 'Simulated MCP73871 status'
                : 'MCP73871 logic charger'}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
