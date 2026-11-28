import React, { useRef, useState } from 'react';
import { Check, RotateCcw, Upload } from 'lucide-react';
import { DEFAULT_USER_PROFILE, UserProfile } from '../data/floors';

interface SettingsScreenProps {
  profile: UserProfile;
  onUpdateProfile: (next: UserProfile) => void;
}

export const SettingsScreen: React.FC<SettingsScreenProps> = ({
  profile,
  onUpdateProfile,
}) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [draft, setDraft] = useState<UserProfile>(profile);
  const [savedToast, setSavedToast] = useState(false);

  const handleImageUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        const updated = { ...draft, avatarUrl: reader.result };
        setDraft(updated);
        onUpdateProfile(updated);
      }
    };
    reader.readAsDataURL(file);
  };

  const handleResetAvatar = () => {
    const updated = { ...draft, avatarUrl: DEFAULT_USER_PROFILE.avatarUrl };
    setDraft(updated);
    onUpdateProfile(updated);
  };

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    onUpdateProfile({
      ...draft,
      name: draft.name.trim() || 'User',
    });
    setSavedToast(true);
    window.setTimeout(() => setSavedToast(false), 2000);
  };

  return (
    <div>
      <div className="section-header-row">
        <h1 className="section-heading">User Settings</h1>
      </div>

      <form className="health-card form-stack" onSubmit={handleSave}>
        <div className="avatar-upload-row">
          <img
            src={draft.avatarUrl}
            alt="User profile"
            referrerPolicy="no-referrer"
            className="avatar-preview-lg"
          />
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            <div style={{ fontWeight: 700, fontSize: 15 }}>Profile Photo</div>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
              <input
                ref={fileInputRef}
                type="file"
                accept="image/*"
                style={{ display: 'none' }}
                onChange={handleImageUpload}
              />
              <button
                type="button"
                className="btn-secondary"
                onClick={() => fileInputRef.current?.click()}
              >
                <Upload size={15} />
                Upload Image
              </button>
              {draft.avatarUrl !== DEFAULT_USER_PROFILE.avatarUrl && (
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={handleResetAvatar}
                >
                  <RotateCcw size={15} />
                  Reset
                </button>
              )}
            </div>
          </div>
        </div>

        <div className="field-group">
          <label className="field-label" htmlFor="settings-name">
            Name
          </label>
          <input
            id="settings-name"
            type="text"
            className="field-input"
            placeholder="Enter rider name"
            value={draft.name}
            onChange={(e) => setDraft({ ...draft, name: e.target.value })}
          />
        </div>

        <div className="field-group">
          <label className="field-label" htmlFor="settings-dob">
            DOB
          </label>
          <input
            id="settings-dob"
            type="date"
            className="field-input"
            value={draft.dob}
            onChange={(e) => setDraft({ ...draft, dob: e.target.value })}
          />
        </div>

        <div className="field-group">
          <label className="field-label" htmlFor="settings-ec-name">
            Emergency Contact
          </label>
          <input
            id="settings-ec-name"
            type="text"
            className="field-input"
            placeholder="Caregiver or family member"
            value={draft.emergencyContactName}
            onChange={(e) =>
              setDraft({ ...draft, emergencyContactName: e.target.value })
            }
          />
        </div>

        <div className="field-group">
          <label className="field-label" htmlFor="settings-ec-phone">
            Emergency Contact Phone
          </label>
          <input
            id="settings-ec-phone"
            type="tel"
            className="field-input"
            placeholder="(555) 123-4567"
            value={draft.emergencyContactPhone}
            onChange={(e) =>
              setDraft({ ...draft, emergencyContactPhone: e.target.value })
            }
          />
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginTop: 4 }}>
          <button type="submit" className="btn-primary">
            Save Profile
          </button>
          {savedToast && (
            <span
              style={{
                fontSize: 14,
                fontWeight: 600,
                color: 'var(--health-green-text)',
                display: 'inline-flex',
                alignItems: 'center',
                gap: 6,
              }}
            >
              <Check size={16} />
              Saved
            </span>
          )}
        </div>
      </form>
    </div>
  );
};
