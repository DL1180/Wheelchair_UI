import React, { useCallback, useEffect, useRef, useState } from 'react';
import { BatteryCharging, Home, MapPin, Settings } from 'lucide-react';
import {
  DEFAULT_FLOOR,
  DEFAULT_USER_PROFILE,
  FLOORS,
  NavState,
  PageId,
  Room,
  UserProfile,
} from './data/floors';
import { HomeScreen } from './components/HomeScreen';
import { NavScreen } from './components/NavScreen';
import { BatteryScreen } from './components/BatteryScreen';
import { SettingsScreen } from './components/SettingsScreen';

const DEMO_WAIT_MS = 5000;
const PROFILE_STORAGE_KEY = 'wheelchair_user_profile_v1';

function loadProfile(): UserProfile {
  try {
    const raw = window.localStorage.getItem(PROFILE_STORAGE_KEY);
    if (!raw) return DEFAULT_USER_PROFILE;
    const parsed = JSON.parse(raw) as Partial<UserProfile>;
    const avatarUrl =
      !parsed.avatarUrl || parsed.avatarUrl === '/assets/aistudio/person_icon_63940dd9.png'
        ? DEFAULT_USER_PROFILE.avatarUrl
        : parsed.avatarUrl;
    return {
      name: parsed.name || DEFAULT_USER_PROFILE.name,
      dob: parsed.dob || '',
      emergencyContactName: parsed.emergencyContactName || '',
      emergencyContactPhone: parsed.emergencyContactPhone || '',
      avatarUrl,
    };
  } catch {
    return DEFAULT_USER_PROFILE;
  }
}

export const App: React.FC = () => {
  const [activePage, setActivePage] = useState<PageId>('HOME');
  const [profile, setProfile] = useState<UserProfile>(loadProfile);

  const [currentFloor, setCurrentFloor] = useState<string>(DEFAULT_FLOOR);
  const [spot, setSpot] = useState<string | null>(null);
  const floorSpotMemoryRef = useRef<Record<string, string | null>>({});

  const [selectedDest, setSelectedDest] = useState<string | null>(null);
  const [navState, setNavState] = useState<NavState>('IDLE');
  const [alreadyHereName, setAlreadyHereName] = useState<string | null>(null);

  const navTimerRef = useRef<number | null>(null);
  const arriveTimerRef = useRef<number | null>(null);
  const hintTimerRef = useRef<number | null>(null);

  const clearTripTimers = useCallback(() => {
    if (navTimerRef.current !== null) {
      window.clearTimeout(navTimerRef.current);
      navTimerRef.current = null;
    }
    if (arriveTimerRef.current !== null) {
      window.clearTimeout(arriveTimerRef.current);
      arriveTimerRef.current = null;
    }
  }, []);

  useEffect(() => {
    return () => {
      clearTripTimers();
      if (hintTimerRef.current !== null) {
        window.clearTimeout(hintTimerRef.current);
      }
    };
  }, [clearTripTimers]);

  const handleUpdateProfile = (next: UserProfile) => {
    setProfile(next);
    try {
      window.localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(next));
    } catch {
      // Ignore storage quota errors for large avatars
    }
  };

  const resetNavigation = useCallback(() => {
    clearTripTimers();
    setSelectedDest(null);
    setNavState('IDLE');
    setAlreadyHereName(null);
  }, [clearTripTimers]);

  const changeFloor = (nextFloor: string) => {
    if (navState === 'NAVIGATING') return;
    if (!FLOORS[nextFloor]) return;

    floorSpotMemoryRef.current[currentFloor] = spot;
    const restoredSpot = floorSpotMemoryRef.current[nextFloor] ?? null;

    setCurrentFloor(nextFloor);
    setSpot(restoredSpot);
    resetNavigation();
  };

  const handleSelectRoom = (room: Room) => {
    if (navState !== 'IDLE') return;

    if (room.name === spot) {
      setAlreadyHereName(room.name);
      if (hintTimerRef.current !== null) {
        window.clearTimeout(hintTimerRef.current);
      }
      hintTimerRef.current = window.setTimeout(() => {
        setAlreadyHereName(null);
      }, 2000);
      return;
    }

    setAlreadyHereName(null);
    setSelectedDest(room.name);
    setNavState('NAVIGATING');
    setSpot(null);

    clearTripTimers();
    navTimerRef.current = window.setTimeout(() => {
      setSpot(room.name);
      setNavState('ARRIVED');

      arriveTimerRef.current = window.setTimeout(() => {
        setSelectedDest(null);
        setNavState('IDLE');
      }, 3000);
    }, DEMO_WAIT_MS);
  };

  const tabs: { id: PageId; label: string; icon: React.ReactNode }[] = [
    { id: 'NAV', label: 'Travel', icon: <MapPin size={22} /> },
    { id: 'HOME', label: 'Home', icon: <Home size={22} /> },
    { id: 'BATTERY', label: 'Battery', icon: <BatteryCharging size={22} /> },
  ];

  return (
    <div className="pi-viewport">
      <div className="app-shell">
        <header className="top-header">
          <div className="top-header-inner">
            <button
              type="button"
              className="user-greeting-btn"
              onClick={() => setActivePage('SETTINGS')}
            >
              <img
                src={profile.avatarUrl}
                alt={profile.name}
                referrerPolicy="no-referrer"
                className="user-avatar"
              />
              <span className="user-greeting-text">Hi, {profile.name}</span>
            </button>

            <button
              type="button"
              className={`icon-action-btn${activePage === 'SETTINGS' ? ' active' : ''}`}
              aria-label="Settings"
              onClick={() =>
                setActivePage((prev) => (prev === 'SETTINGS' ? 'HOME' : 'SETTINGS'))
              }
            >
              <Settings size={20} />
            </button>
          </div>
        </header>

        <main
          className={`main-workspace${activePage === 'NAV' ? ' main-workspace--travel' : ''}`}
        >
          {activePage === 'HOME' && (
            <HomeScreen
              currentFloor={currentFloor}
              spot={spot}
              navState={navState}
              selectedDest={selectedDest}
              profile={profile}
              onNavigateTab={setActivePage}
            />
          )}

          {activePage === 'NAV' && (
            <NavScreen
              currentFloor={currentFloor}
              spot={spot}
              selectedDest={selectedDest}
              navState={navState}
              alreadyHereName={alreadyHereName}
              onChangeFloor={changeFloor}
              onSelectRoom={handleSelectRoom}
              onStop={resetNavigation}
            />
          )}

          {activePage === 'BATTERY' && <BatteryScreen />}

          {activePage === 'SETTINGS' && (
            <SettingsScreen
              profile={profile}
              onUpdateProfile={handleUpdateProfile}
            />
          )}
        </main>

        <nav className="bottom-nav" aria-label="Primary Navigation">
          <div className="bottom-nav-inner">
            {tabs.map((tab) => {
              const active = activePage === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  className={`bottom-tab${active ? ' active' : ''}`}
                  onClick={() => setActivePage(tab.id)}
                >
                  {tab.icon}
                  <span className="bottom-tab-label">{tab.label}</span>
                </button>
              );
            })}
          </div>
        </nav>
      </div>
    </div>
  );
};

export default App;
