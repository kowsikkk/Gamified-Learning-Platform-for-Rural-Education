import { useState, useEffect, useCallback } from 'react';
import api from '../../services/api';
import AvatarDisplay from '../../components/AvatarDisplay';
import { useTranslation } from '../../utils/i18n';
import './Student.css';

const Leaderboard = () => {
  const { t } = useTranslation();
  const [students, setStudents] = useState([]);
  const [loading, setLoading] = useState(true);

  const fetchLeaderboard = useCallback(() => {
    api.get('/leaderboard')
      .then(r => setStudents(r.data.data || []))
      .catch(() => setStudents([]))
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    fetchLeaderboard();

    const handleProfileChange = () => fetchLeaderboard();
    window.addEventListener('profilechanged', handleProfileChange);
    return () => window.removeEventListener('profilechanged', handleProfileChange);
  }, [fetchLeaderboard]);

  const rankEmoji = (i) => {
    if (i === 0) return '🥇';
    if (i === 1) return '🥈';
    if (i === 2) return '🥉';
    return `#${i + 1}`;
  };

  if (loading) return <div className="loading">{t('loading')}</div>;

  return (
    <div className="page">
      <h1>🏆 {t('leaderboardTitle')}</h1>
      <div className="card">
        {students.length === 0 ? (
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
              <span style={{ width: 80, textAlign: 'right' }}>{t('class')} / Lv</span>
            </div>
            {students.map((s, i) => (
              <div key={s.studentId || i} className={`leaderboard-row ${i < 3 ? `rank-${i+1}` : ''}`} style={{ display: 'flex', alignItems: 'center' }}>
                <div className="leaderboard-rank" style={{ width: 56 }}>{rankEmoji(i)}</div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 12, flex: 1 }}>
                  <AvatarDisplay avatar={s.avatar || 'boy'} frame={s.profileFrame || 'none'} size={34} />
                  <div>
                    <div style={{ fontWeight: 600, color: 'var(--text-primary)' }}>{s.name}</div>
                    <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>{s.school || 'Rural Model School'}</div>
                  </div>
                </div>
                <div className="leaderboard-xp" style={{ width: 90, textAlign: 'right' }}>⚡ {s.xp}</div>
                <div style={{ width: 80, textAlign: 'right', color: 'var(--purple)', fontWeight: 600, fontSize: '0.9rem' }}>
                  Lv.{s.level || 1}
                </div>
              </div>
            ))}
          </>
        )}
      </div>
    </div>
  );
};

export default Leaderboard;
