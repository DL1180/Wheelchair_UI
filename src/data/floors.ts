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
  kind: 'elevator' | 'door' | 'lab' | 'bathroom' | 'desk' | 'cafe' | 'exhibit' | 'entrance';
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
  avatarUrl: '/assets/aistudio/person_icon_bb95dfd5.png',
};

export function roomDoorX(room: Room): number {
  return room.x + room.w / 2;
}

export function roomDoorY(room: Room): number {
  return room.top ? room.y + room.h : room.y;
}

export const DEFAULT_FLOOR = '6th Floor';
export const HALL_Y = 0.55;
export const START_X = 0.30;

export const FLOORS: Record<string, Room[]> = {
  '6th Floor': [
    { name: 'Elevators', subtitle: 'Main Lift Bank', x: 0.27, y: 0.04, w: 0.40, h: 0.27, top: true, kind: 'elevator' },
    { name: 'Bathroom', subtitle: 'Accessible Restroom', x: 0.46, y: 0.80, w: 0.22, h: 0.15, top: false, kind: 'bathroom' },
    { name: 'Lab Rooms', subtitle: 'Engineering Labs', x: 0.75, y: 0.04, w: 0.22, h: 0.37, top: true, kind: 'lab' },
    { name: 'Door 1', subtitle: 'North Corridor', x: 0.03, y: 0.28, w: 0.13, h: 0.11, top: true, kind: 'door' },
  ],
  Lobby: [
    { name: 'Elevators', subtitle: 'Ground Access', x: 0.05, y: 0.05, w: 0.20, h: 0.32, top: true, kind: 'elevator' },
    { name: 'Front Desk', subtitle: 'Reception & Check-In', x: 0.33, y: 0.05, w: 0.34, h: 0.25, top: true, kind: 'desk' },
    { name: 'Restrooms', subtitle: 'Accessible Facilities', x: 0.75, y: 0.05, w: 0.21, h: 0.30, top: true, kind: 'bathroom' },
    { name: 'Entrance', subtitle: 'Main Building Exit', x: 0.38, y: 0.80, w: 0.24, h: 0.15, top: false, kind: 'entrance' },
  ],
};

export const FLOOR_NAMES = Object.keys(FLOORS);

export const PACK_BATTERIES = 2;
export const BATTERY_AH = 50;
export const DEMO_SOC = 0.82;
export const DEMO_AMPS = 2.4;

const LIFEPO4: [number, number][] = [
  [0, 10.0],
  [10, 12.5],
  [20, 12.8],
  [30, 12.9],
  [40, 13.0],
  [50, 13.0],
  [60, 13.1],
  [70, 13.2],
  [80, 13.3],
  [90, 13.4],
  [100, 13.6],
];

export function packVolts(socPercent: number): number {
  for (let i = 1; i < LIFEPO4.length; i++) {
    if (socPercent <= LIFEPO4[i][0]) {
      const t = (socPercent - LIFEPO4[i - 1][0]) / (LIFEPO4[i][0] - LIFEPO4[i - 1][0]);
      return PACK_BATTERIES * (LIFEPO4[i - 1][1] + t * (LIFEPO4[i][1] - LIFEPO4[i - 1][1]));
    }
  }
  return PACK_BATTERIES * LIFEPO4[LIFEPO4.length - 1][1];
}

export interface Esp32Telemetry {
  esp32Connected: boolean;
  rosConnected: boolean;
  lidarConnected: boolean;
  realSenseConnected: boolean;
  motionText: string;
  motionTone: 'ok' | 'danger' | 'muted';
  obstacleText: string;
  obstacleTone: 'ok' | 'danger' | 'muted';
  communicationText: string;
  communicationTone: 'ok' | 'danger' | 'muted';
  distanceText: string;
}

export const INITIAL_TELEMETRY: Esp32Telemetry = {
  esp32Connected: false,
  rosConnected: false,
  lidarConnected: false,
  realSenseConnected: false,
  motionText: 'Stopped',
  motionTone: 'danger',
  obstacleText: 'Unknown',
  obstacleTone: 'muted',
  communicationText: 'Disconnected',
  communicationTone: 'danger',
  distanceText: '-- mm',
};
