export type PageId = 'NAV' | 'HOME' | 'BATTERY' | 'SETTINGS';
export type NavState = 'IDLE' | 'NAVIGATING' | 'ARRIVED';

export interface Room {
  name: string;
  subtitle: string;
  x: number;
  y: number;
  w: number;
  h: number;
  top: boolean;
  kind: 'elevator' | 'hallway' | 'lab' | 'bathroom' | 'desk' | 'lecture' | 'common' | 'door' | 'entrance';
  imageUrl?: string;
}

export interface UserProfile {
  name: string;
  dob: string;
  emergencyContactName: string;
  emergencyContactPhone: string;
  avatarUrl: string;
}

export const DEFAULT_USER_PROFILE: UserProfile = {
  name: 'User',
  dob: '',
  emergencyContactName: '',
  emergencyContactPhone: '',
  avatarUrl: '/assets/person-icon.png',
};

export const DEFAULT_FLOOR = '6th Floor';

export const FLOORS: Record<string, Room[]> = {
  '6th Floor': [
    { name: 'Elevators', subtitle: '', x: 0.27, y: 0.04, w: 0.40, h: 0.27, top: true, kind: 'elevator', imageUrl: '/assets/elevators.jpg' },
    { name: 'Room 645', subtitle: '', x: 0.75, y: 0.04, w: 0.22, h: 0.37, top: true, kind: 'lab', imageUrl: '/assets/room-645.jpg' },
    { name: 'Hallway 1', subtitle: '', x: 0.03, y: 0.28, w: 0.13, h: 0.11, top: true, kind: 'hallway', imageUrl: '/assets/hallway-1.jpg' },
    { name: 'Womens Bathroom', subtitle: '', x: 0.46, y: 0.80, w: 0.22, h: 0.15, top: false, kind: 'bathroom', imageUrl: '/assets/womens-bathroom.jpg' },
  ],
  Lobby: [
    { name: 'Front Desk', subtitle: '', x: 0.33, y: 0.05, w: 0.34, h: 0.25, top: true, kind: 'desk' },
    { name: 'Elevators', subtitle: '', x: 0.05, y: 0.05, w: 0.20, h: 0.32, top: true, kind: 'elevator' },
    { name: 'Lecture Room', subtitle: '', x: 0.75, y: 0.05, w: 0.21, h: 0.30, top: true, kind: 'lecture' },
    { name: 'Common Area', subtitle: '', x: 0.38, y: 0.80, w: 0.24, h: 0.15, top: false, kind: 'common' },
  ],
};

export const FLOOR_NAMES = Object.keys(FLOORS);

// Dynamic battery telemetry model (shared by Home and Battery pages).
// Defaults to unavailable until live ESP32 ADS1115 / MCP73871 telemetry is connected.
export const SOC_UNKNOWN = 255;

export interface BatteryTelemetry {
  controllerConnected: boolean;
  simulated: boolean;
  voltagesValid: boolean;
  driveMillivolts: number | null;
  driveSocPercent: number; // 0..100 when validated; 255 when unknown
  logicMillivolts: number | null;
  chargerPresent: boolean;
  charging: boolean;
  chargeComplete: boolean;
  chargerFault: boolean;
}

export const INITIAL_BATTERY_TELEMETRY: BatteryTelemetry = {
  controllerConnected: false,
  simulated: false,
  voltagesValid: false,
  driveMillivolts: null,
  driveSocPercent: SOC_UNKNOWN,
  logicMillivolts: null,
  chargerPresent: false,
  charging: false,
  chargeComplete: false,
  chargerFault: false,
};

export const SIMULATED_BATTERY_TELEMETRY: BatteryTelemetry = {
  controllerConnected: true,
  simulated: true,
  voltagesValid: true,
  driveMillivolts: 26420,
  driveSocPercent: SOC_UNKNOWN, // Kept unvalidated (no linear voltage-to-% approximation for LiFePO4)
  logicMillivolts: 3860,
  chargerPresent: true,
  charging: true,
  chargeComplete: false,
  chargerFault: false,
};

export function millivoltsToVolts(mv: number): number {
  return mv / 1000.0;
}

export function hasValidDriveVoltage(b: BatteryTelemetry): boolean {
  return (b.controllerConnected || b.simulated) && b.voltagesValid && b.driveMillivolts !== null && b.driveMillivolts >= 0;
}

export function hasValidLogicVoltage(b: BatteryTelemetry): boolean {
  return (b.controllerConnected || b.simulated) && b.voltagesValid && b.logicMillivolts !== null && b.logicMillivolts >= 0;
}

export function hasValidDriveSoc(b: BatteryTelemetry): boolean {
  return (b.controllerConnected || b.simulated) && b.driveSocPercent >= 0 && b.driveSocPercent <= 100;
}

export function formatDriveVoltage(b: BatteryTelemetry, unavailableText = 'Unavailable'): string {
  if (!hasValidDriveVoltage(b) || b.driveMillivolts === null) return unavailableText;
  return `${millivoltsToVolts(b.driveMillivolts).toFixed(2)} V`;
}

export function formatLogicVoltage(b: BatteryTelemetry, unavailableText = 'Unavailable'): string {
  if (!hasValidLogicVoltage(b) || b.logicMillivolts === null) return unavailableText;
  return `${millivoltsToVolts(b.logicMillivolts).toFixed(2)} V`;
}

export function formatDriveCharge(b: BatteryTelemetry, unavailableText = 'Unavailable'): string {
  return hasValidDriveSoc(b) ? `${b.driveSocPercent}%` : unavailableText;
}

export function formatLogicChargingStatus(b: BatteryTelemetry): string {
  if (!b.controllerConnected && !b.simulated) return 'Unavailable';
  if (!b.voltagesValid) return 'Unknown';
  if (b.chargerFault) return 'Fault';
  if (b.chargeComplete) return 'Complete';
  if (b.charging) return 'Charging';
  if (!b.chargerPresent) return 'Not Connected';
  return 'Unknown';
}
