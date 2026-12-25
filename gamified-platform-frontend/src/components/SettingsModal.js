import React, { useState, useEffect } from 'react';
import { audioEngine } from '../utils/audioEngine';
import { useTranslation } from '../utils/i18n';
import { THEMES, applyTheme } from '../utils/themeEngine';
import { offlineStorage } from '../utils/offlineStorage';
import './SettingsModal.css';

const SettingsModal = ({ isOpen, onClose }) => {
  const { t, lang, setLanguage } = useTranslation();
  const [sfx, setSfx] = useState(audioEngine.soundEnabled);
  const [music, setMusic] = useState(audioEngine.musicEnabled);
  const [currentTheme, setCurrentTheme] = useState(localStorage.getItem('eduquest_theme') || 'default');
  const [cachedLessons, setCachedLessons] = useState(0);
  const [storageEst, setStorageEst] = useState(null);
  const [clearing, setClearing] = useState(false);

  useEffect(() => {
    offlineStorage.getDownloadedLessons().then(l => setCachedLessons(l.length));
    offlineStorage.getStorageEstimate().then(est => setStorageEst(est));
  }, [isOpen]);

  const handleToggleSfx = () => {
    const val = audioEngine.toggleSound();
    setSfx(val);
    if (val) audioEngine.playClick();
  };

  const handleToggleMusic = () => {
    const val = audioEngine.toggleMusic();
    setMusic(val);
  };

  const handleLanguageChange = (newLang) => {
    setLanguage(newLang);
    audioEngine.playClick();
  };

  const handleThemeChange = (tId) => {
    setCurrentTheme(tId);
    applyTheme(tId);
    audioEngine.playClick();
  };

  const handleClearCache = async () => {
    setClearing(true);
    await offlineStorage.clearAllOfflineData();
    setCachedLessons(0);
    setClearing(false);
    audioEngine.playClick();
  };

  if (!isOpen) return null;

  return (
    <div className="settings-overlay" onClick={onClose}>
      <div className="settings-modal" onClick={e => e.stopPropagation()}>
        <div className="settings-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ fontSize: '1.3rem' }}>⚙️</span>
            <h3>{t('systemSettings')}</h3>
          </div>
          <button className="settings-close" onClick={onClose}>✕</button>
        </div>

        <div className="settings-body">
          {/* Language */}
          <div className="setting-section">
            <label className="setting-label">🌐 {t('language')}</label>
            <div className="btn-group">
              <button
                className={`choice-btn ${lang === 'en' ? 'active' : ''}`}
                onClick={() => handleLanguageChange('en')}
              >
                English
              </button>
              <button
                className={`choice-btn ${lang === 'ta' ? 'active' : ''}`}
                onClick={() => handleLanguageChange('ta')}
              >
                தமிழ் (Tamil)
              </button>
            </div>
          </div>

          {/* Sound & Audio */}
          <div className="setting-section">
            <label className="setting-label">🔊 Audio Settings</label>
            <div className="setting-row">
              <span>{t('soundEffects')}</span>
              <button className={`toggle-switch ${sfx ? 'on' : 'off'}`} onClick={handleToggleSfx}>
                {sfx ? 'ON' : 'OFF'}
              </button>
            </div>
            <div className="setting-row">
              <span>{t('music')} (Ambient Synth)</span>
              <button className={`toggle-switch ${music ? 'on' : 'off'}`} onClick={handleToggleMusic}>
                {music ? 'ON' : 'OFF'}
              </button>
            </div>
          </div>

          {/* Theme */}
          <div className="setting-section">
            <label className="setting-label">🎨 {t('themeMode')}</label>
            <div className="theme-grid">
              {Object.values(THEMES).map(th => (
                <button
                  key={th.id}
                  className={`theme-chip ${currentTheme === th.id ? 'active' : ''}`}
                  onClick={() => handleThemeChange(th.id)}
                >
                  <span className="theme-color-dot" style={{ background: th.vars['--accent'] }} />
                  {th.name}
                </button>
              ))}
            </div>
          </div>

          {/* Offline Storage */}
          <div className="setting-section">
            <label className="setting-label">💾 {t('storageUsage')}</label>
            <div className="setting-row">
              <span>Cached Lessons for Offline:</span>
              <strong>{cachedLessons} lesson(s)</strong>
            </div>
            {storageEst && (
              <div className="setting-row">
                <span>Browser Storage Used:</span>
                <strong>{storageEst.usageMb} MB / {storageEst.quotaMb} MB</strong>
              </div>
            )}
            {cachedLessons > 0 && (
              <button
                className="btn-danger-outline"
                style={{ width: '100%', marginTop: 8 }}
                onClick={handleClearCache}
                disabled={clearing}
              >
                {clearing ? 'Clearing...' : t('clearOfflineData')}
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};

export default SettingsModal;
