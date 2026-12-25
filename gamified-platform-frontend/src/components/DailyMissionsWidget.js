import React, { useState, useEffect } from 'react';
import { getDailyMissions, claimDailyMission } from '../services/studentService';
import { audioEngine } from '../utils/audioEngine';
import { useTranslation } from '../utils/i18n';

const DailyMissionsWidget = ({ onClaimSuccess }) => {
  const { t } = useTranslation();
  const [missions, setMissions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [claimingId, setClaimingId] = useState(null);
  const [feedback, setFeedback] = useState('');

  const fetchMissions = async () => {
    try {
      setLoading(true);
      const res = await getDailyMissions();
      setMissions(res.data.data || []);
    } catch (e) {
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchMissions();
  }, []);

  const handleClaim = async (smId) => {
    setClaimingId(smId);
    try {
      const res = await claimDailyMission(smId);
      if (res.data.data?.success) {
        audioEngine.playLevelUp();
        setFeedback(`+${res.data.data.xpAdded} XP & +${res.data.data.coinsAdded} Coins!`);
        fetchMissions();
        if (onClaimSuccess) onClaimSuccess();
      } else {
        setFeedback(res.data.data?.message || 'Failed to claim');
      }
    } catch (e) {
      setFeedback('Claim failed');
    } finally {
      setClaimingId(null);
      setTimeout(() => setFeedback(''), 3500);
    }
  };

  if (loading) return <div style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>Loading missions...</div>;
  if (missions.length === 0) return null;

  return (
    <div className="card" style={{ marginBottom: 20 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
        <h3 style={{ margin: 0 }}>🎯 {t('dailyMissions')}</h3>
        <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>{t('resetsMidnight') || 'Resets midnight'}</span>
      </div>

      {feedback && (
        <div style={{
          background: 'rgba(16, 185, 129, 0.15)', color: '#10b981',
          padding: '6px 12px', borderRadius: 6, fontSize: '0.82rem',
          fontWeight: 600, textAlign: 'center', marginBottom: 10
        }}>
          {feedback}
        </div>
      )}

      <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        {missions.map(sm => {
          const m = sm.mission;
          const pct = Math.min(100, Math.round(((sm.currentCount || 0) / (m.targetCount || 1)) * 100));
          return (
            <div
              key={sm.id}
              style={{
                display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                padding: '10px 14px', borderRadius: 8,
                background: 'var(--bg-surface)', border: '1px solid var(--border)'
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: 12, flex: 1 }}>
                <span style={{ fontSize: '1.5rem' }}>{m.icon || '⚡'}</span>
                <div style={{ flex: 1 }}>
                  <div style={{ fontWeight: 600, fontSize: '0.88rem', color: 'var(--text-primary)' }}>
                    {m.title}
                  </div>
                  <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', marginBottom: 4 }}>
                    {m.description} • <span style={{ color: 'var(--accent)' }}>+{m.xpReward} XP</span>, <span style={{ color: 'var(--amber)' }}>+{m.coinsReward} 🪙</span>
                  </div>
                  <div className="progress-bar-wrap" style={{ height: 5, maxWidth: 200 }}>
                    <div className="progress-bar-fill" style={{ width: `${pct}%`, background: sm.completed ? 'var(--green)' : 'var(--accent)' }} />
                  </div>
                </div>
              </div>

              <div>
                {sm.claimed ? (
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', fontWeight: 600 }}>✓ {t('claimed')}</span>
                ) : sm.completed ? (
                  <button
                    className="btn btn-primary"
                    style={{ padding: '5px 12px', fontSize: '0.78rem', background: '#10b981', borderColor: '#10b981' }}
                    onClick={() => handleClaim(sm.id)}
                    disabled={claimingId === sm.id}
                  >
                    {claimingId === sm.id ? 'Claiming...' : `🎁 ${t('claim')}`}
                  </button>
                ) : (
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                    {sm.currentCount || 0}/{m.targetCount}
                  </span>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default DailyMissionsWidget;
