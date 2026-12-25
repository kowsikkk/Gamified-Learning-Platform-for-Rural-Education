import { useState, useEffect, useCallback } from 'react';
import api from '../../services/api';
import AvatarDisplay from '../../components/AvatarDisplay';
import { useTranslation } from '../../utils/i18n';
import './Student.css';

const Leaderboard = () => {
  const { t } = useTranslation();
  const [entries, setEntries] = useState([]);
  const [loading, setLoading] = useState(true);

  const fetchLeaderboard = useCallback(() => {
    api.get('/leaderboard')
      .then(r => setEntries(r.data.data || []))
      .catch(() => setEntries([]))
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    fetchLeaderboard();
    const handleProfileChange = () => fetchLeaderboard();
    window.addEventListener('profilechanged', handleProfileChange);
    return () => window.removeEventListener('profilechanged', handleProfileChange);
  }, [fetchLeaderboard]);

  const rankEmoji = (rank) => {
    if (rank === 1) return '🥇';
    if (rank === 2) return '🥈';
    if (rank === 3) return '🥉';
    return `#${rank}`;
  };

  if (loading) return <div className="loading">{t('loading')}</div>;

  return (
    <div className="page">
      <h1>🏆 {t('leaderboardTitle')}</h1>
      <div className="card">
        {entries.length === 0 ? (
          <div style={{ textAlign: 'center', padding: 48, color: 'var(--text-muted)' }}>
            <div style={{ fontSize: '3rem', marginBottom: 14 }}>🏆</div>
            <p>{t('leaderboardEmpty')}</p>
          </div>
        ) : (
          <>
            <div style={{ display: 'flex', alignItems: 'center', padding: '8px 16px', color: 'var(--text-muted)', fontSize: '0.78rem', fontWeight: 600, letterSpacing: '0.06em', textTransform: 'uppercase', borderBottom: '1px solid var(--border)' }}>
              <span style={{ width: 56 }}>{t('rank')}</span>
              <span style={{ flex: 1 }}>{t('student')}</span>
              <span style={{ width: 90, textAlign: 'right' }}>XP</span>
              <span style={{ width: 80, textAlign: 'right' }}>Lv</span>
            </div>
            {entries.map((entry, i) => {
              const rank = entry.rank || i + 1;
              return (
                <div key={`${rank}-${entry.displayName || i}`} className={`leaderboard-row ${rank <= 3 ? `rank-${rank}` : ''}`} style={{ display: 'flex', alignItems: 'center' }}>
                  <div className="leaderboard-rank" style={{ width: 56 }}>{rankEmoji(rank)}</div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 12, flex: 1 }}>
                    <AvatarDisplay avatar={entry.avatar || 'boy'} frame={entry.profileFrame || 'none'} size={34} />
                    <div style={{ fontWeight: 600, color: 'var(--text-primary)' }}>
                      {entry.displayName || entry.name || 'Scholar'}
                    </div>
                  </div>
                  <div className="leaderboard-xp" style={{ width: 90, textAlign: 'right' }}>⚡ {entry.xp}</div>
                  <div style={{ width: 80, textAlign: 'right', color: 'var(--purple)', fontWeight: 600, fontSize: '0.9rem' }}>
                    Lv.{entry.level || 1}
                  </div>
                </div>
              );
            })}
          </>
        )}
      </div>
    </div>
  );
};

export default Leaderboard;
