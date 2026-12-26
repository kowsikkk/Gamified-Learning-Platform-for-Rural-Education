import { useState, useEffect, useCallback } from 'react';
import { getLeaderboardPaged } from '../../services/studentService';
import AvatarDisplay from '../../components/AvatarDisplay';
import { useTranslation } from '../../utils/i18n';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import './Student.css';

const PAGE_SIZE = 20;

const Leaderboard = () => {
  const { t } = useTranslation();
  const { isReady, isOnline } = useBackendReadiness();
  const [entries, setEntries] = useState([]);
  const [page, setPage] = useState(0);
  const [meta, setMeta] = useState({ totalPages: 1, totalElements: 0, hasNext: false, hasPrevious: false });
  const [loading, setLoading] = useState(true);

  const fetchLeaderboard = useCallback((targetPage = page) => {
    if (!isOnline || !isReady) {
      setLoading(false);
      return;
    }
    getLeaderboardPaged(targetPage, PAGE_SIZE)
      .then(r => {
        const data = r.data?.data;
        if (Array.isArray(data)) {
          setEntries(data);
          setMeta({ totalPages: 1, totalElements: data.length, hasNext: false, hasPrevious: false });
        } else if (data) {
          setEntries(data.content || []);
          setMeta({
            totalPages: data.totalPages || 1,
            totalElements: data.totalElements || 0,
            hasNext: !!data.hasNext,
            hasPrevious: !!data.hasPrevious
          });
        }
      })
      .catch(() => setEntries([]))
      .finally(() => setLoading(false));
  }, [page, isOnline, isReady]);

  useEffect(() => {
    fetchLeaderboard(page);
    const handleProfileChange = () => fetchLeaderboard(page);
    window.addEventListener('profilechanged', handleProfileChange);
    return () => window.removeEventListener('profilechanged', handleProfileChange);
  }, [fetchLeaderboard, page]);

  const rankEmoji = (rank) => {
    if (rank === 1) return '🥇';
    if (rank === 2) return '🥈';
    if (rank === 3) return '🥉';
    return `#${rank}`;
  };

  if (loading) return <div className="loading">{t('loading')}</div>;

  return (
    <div className="page">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
        <h1>🏆 {t('leaderboardTitle')}</h1>
        {meta.totalElements > 0 && (
          <span style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
            {meta.totalElements} scholars • Page {page + 1} of {Math.max(1, meta.totalPages)}
          </span>
        )}
      </div>

      <div className="card">
        {entries.length === 0 ? (
          <div style={{ textAlign: 'center', padding: 48, color: 'var(--text-muted)' }}>
            <div style={{ fontSize: '3rem', marginBottom: 14 }}>🏆</div>
            <p>{t('leaderboardEmpty')}</p>
          </div>
        ) : (
          <>
            <div className="leaderboard-head-row">
              <span className="lb-col-rank">{t('rank')}</span>
              <span className="lb-col-student">{t('student')}</span>
              <span className="lb-col-xp">XP</span>
              <span className="lb-col-lv">Lv</span>
            </div>
            {entries.map((entry, i) => {
              const rank = entry.rank || i + 1;
              return (
                <div key={`${rank}-${entry.displayName || i}-${i}`} className={`leaderboard-row ${rank <= 3 ? `rank-${rank}` : ''}`}>
                  <div className="leaderboard-rank lb-col-rank">{rankEmoji(rank)}</div>
                  <div className="leaderboard-student lb-col-student">
                    <AvatarDisplay avatar={entry.avatar || 'boy'} frame={entry.profileFrame || 'none'} size={30} />
                    <div className="leaderboard-name-wrap">
                      <div className="leaderboard-name">
                        {entry.displayName || entry.name || 'Scholar'}
                      </div>
                      <div className="leaderboard-mobile-lv">Lv.{entry.level || 1}</div>
                    </div>
                  </div>
                  <div className="leaderboard-xp lb-col-xp">⚡ {entry.xp}</div>
                  <div className="leaderboard-lv lb-col-lv">
                    Lv.{entry.level || 1}
                  </div>
                </div>
              );
            })}

            {meta.totalPages > 1 && (
              <div className="leaderboard-pagination">
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={!meta.hasPrevious}
                  onClick={() => setPage(p => Math.max(0, p - 1))}
                >
                  ← Previous
                </button>
                <span style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                  Page {page + 1} / {meta.totalPages}
                </span>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={!meta.hasNext}
                  onClick={() => setPage(p => p + 1)}
                >
                  Next →
                </button>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
};

export default Leaderboard;
