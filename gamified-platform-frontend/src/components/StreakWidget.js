import React, { useState, useEffect } from 'react';
import { getStreak, claimStreakBonus } from '../services/studentService';
import { audioEngine } from '../utils/audioEngine';
import { useTranslation } from '../utils/i18n';
import './StreakWidget.css';

const StreakWidget = ({ onStreakUpdate }) => {
  const { t } = useTranslation();
  const [streakData, setStreakData] = useState(null);
  const [claiming, setClaiming] = useState(false);
  const [claimMsg, setClaimMsg] = useState('');

  const fetchStreak = async () => {
    try {
      const res = await getStreak();
      setStreakData(res.data.data);
    } catch (e) {}
  };

  useEffect(() => {
    fetchStreak();
  }, []);

  const handleClaim = async () => {
    setClaiming(true);
    try {
      const res = await claimStreakBonus();
      if (res.data.data?.success) {
        audioEngine.playStreak();
        setClaimMsg(`+${res.data.data.xpAdded} XP!`);
        fetchStreak();
        if (onStreakUpdate) onStreakUpdate();
      } else {
        setClaimMsg(res.data.data?.message || 'Already claimed today');
      }
    } catch (e) {
      setClaimMsg('Claim failed');
    } finally {
      setClaiming(false);
      setTimeout(() => setClaimMsg(''), 3500);
    }
  };

  const streak = streakData?.currentStreak || 1;
  const days = [1, 2, 3, 4, 5, 6, 7];

  return (
    <div className="streak-widget-card">
      <div className="streak-header">
        <div className="streak-flame-wrap">
          <span className="flame-icon">🔥</span>
          <div>
            <div className="streak-count">{streak} {streak === 1 ? 'Day' : 'Days'}</div>
            <div className="streak-title">{t('dailyStreak')}</div>
          </div>
        </div>
        <button
          className="streak-claim-btn"
          onClick={handleClaim}
          disabled={claiming}
        >
          {claiming ? 'Claiming...' : '🎁 Claim Bonus'}
        </button>
      </div>

      {claimMsg && <div className="streak-feedback">{claimMsg}</div>}

      <div className="streak-days-row">
        {days.map(d => {
          const active = d <= ((streak - 1) % 7 + 1);
          return (
            <div key={d} className={`day-pill ${active ? 'active' : ''}`}>
              <span className="day-num">D{d}</span>
              <span className="day-icon">{active ? '🔥' : '⚪'}</span>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default StreakWidget;
