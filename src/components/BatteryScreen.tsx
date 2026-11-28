import React from 'react';
import { Activity, BatteryCharging, Gauge, Zap } from 'lucide-react';
import {
  BATTERY_AH,
  DEMO_AMPS,
  DEMO_SOC,
  packVolts,
} from '../data/floors';

export const BatteryScreen: React.FC = () => {
  const chargePercent = Math.round(DEMO_SOC * 100);
  const capacityAh = Math.round(DEMO_SOC * BATTERY_AH);
  const volts = packVolts(chargePercent).toFixed(1);
  const estHours = ((DEMO_SOC * BATTERY_AH) / DEMO_AMPS).toFixed(1);

  const ringRadius = 24;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = ringCircumference * (1 - DEMO_SOC);

  return (
    <div>
      <div className="section-header-row">
        <h1 className="section-heading">Battery Information</h1>
      </div>

      {/* 2x2 Battery Info Grid (System Health & Safety removed) */}
      <div className="battery-grid-2x2">
        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              State of Charge
            </span>
            <BatteryCharging size={20} color="#10B981" />
          </div>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
            <div>
              <div className="metric-value-lg tabular-nums">{chargePercent}%</div>
              <div className="metric-sub">Good health</div>
            </div>
            <svg width="56" height="56" viewBox="0 0 60 60" aria-hidden="true">
              <circle cx="30" cy="30" r={ringRadius} fill="none" stroke="#E4EAF3" strokeWidth="6" />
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
            </svg>
          </div>
        </div>

        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              Usable Capacity
            </span>
            <Activity size={20} color="#4B6BFF" />
          </div>
          <div>
            <div className="metric-value-lg tabular-nums">
              {capacityAh} / {BATTERY_AH} Ah
            </div>
            <div className="metric-sub">LGECOLFP 50 Ah BMS</div>
          </div>
        </div>

        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              Pack Voltage
            </span>
            <Zap size={20} color="#4B6BFF" />
          </div>
          <div>
            <div className="metric-value-lg tabular-nums">{volts} V</div>
            <div className="metric-sub">24V LiFePO4 pack</div>
          </div>
        </div>

        <div className="battery-info-card">
          <div className="battery-info-header">
            <span className="metric-label" style={{ marginBottom: 0 }}>
              Current Draw
            </span>
            <Gauge size={20} color="#4B6BFF" />
          </div>
          <div>
            <div className="metric-value-lg tabular-nums">{DEMO_AMPS.toFixed(1)} A</div>
            <div className="metric-sub tabular-nums">
              ~{estHours} hrs est. runtime
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
