import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { getGameStats, getLearningHistory } from '../../services/studentService';
import { audioEngine } from '../../utils/audioEngine';
import { useTranslation } from '../../utils/i18n';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import './Student.css';

const LearningHistoryPage = () => {
  const { t } = useTranslation();
  const { isReady, isOnline } = useBackendReadiness();
  const [stats, setStats] = useState(null);
  const [timeline, setTimeline] = useState([]);
  const [loading, setLoading] = useState(true);
  const [activeView, setActiveView] = useState('timeline'); // 'timeline' | 'games'
  const navigate = useNavigate();

  useEffect(() => {
    if (!isOnline || !isReady) {
      setLoading(false);
      return;
    }
    Promise.all([getGameStats(), getLearningHistory()])
      .then(([sRes, tRes]) => {
        setStats(sRes.data.data);
        setTimeline(tRes.data.data || []);
      })
      .catch(console.error)
      .finally(() => setLoading(false));
  }, [isOnline, isReady]);

  if (loading) return <div className="loading">{t('loading')}</div>;

  return (
    <div className="page">
      <button className="btn btn-outline" style={{ marginBottom: 16 }} onClick={() => navigate('/student/dashboard')}>
        ← {t('dashboard')}
      </button>

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <h1>📜 {t('learningAndGameHistory')}</h1>
      </div>

      {/* Stats row */}
      {stats && (
        <div className="grid-4" style={{ marginBottom: 20 }}>
          <div className="stat-card" style={{ borderTop: '3px solid var(--accent)' }}>
            <div className="stat-value" style={{ color: 'var(--accent)' }}>🎮 {stats.totalGamesPlayed || 0}</div>
            <div className="stat-label">{t('gamesPlayed')}</div>
          </div>
          <div className="stat-card" style={{ borderTop: '3px solid var(--amber)' }}>
            <div className="stat-value" style={{ color: 'var(--amber)' }}>🎯 {stats.bestScore || 0}%</div>
            <div className="stat-label">{t('bestScore')}</div>
          </div>
          <div className="stat-card" style={{ borderTop: '3px solid var(--green)' }}>
            <div className="stat-value" style={{ color: 'var(--green)' }}>📊 {stats.averageScore || 0}%</div>
            <div className="stat-label">{t('averageScore')}</div>
          </div>
          <div className="stat-card" style={{ borderTop: '3px solid var(--purple, #a855f7)' }}>
            <div className="stat-value" style={{ color: 'var(--purple, #a855f7)' }}>⚡ {stats.totalXpEarned || 0}</div>
            <div className="stat-label">{t('gameXpGained')}</div>
          </div>
        </div>
      )}

      {/* View Switcher */}
      <div className="section-action-btns" style={{ marginBottom: 18 }}>
        <button
          className={`btn ${activeView === 'timeline' ? 'btn-primary' : 'btn-outline'}`}
          onClick={() => { audioEngine.playClick(); setActiveView('timeline'); }}
        >
          ⏱️ {t('chronologicalTimeline')}
        </button>
        <button
          className={`btn ${activeView === 'games' ? 'btn-primary' : 'btn-outline'}`}
          onClick={() => { audioEngine.playClick(); setActiveView('games'); }}
        >
          🎮 {t('recentGamesPlayed')} ({stats?.recentGames?.length || 0})
        </button>
      </div>

      {/* Timeline View */}
      {activeView === 'timeline' && (
        <div className="card">
          <h3>🌟 {t('learningJourneyStream')}</h3>
          {timeline.length === 0 ? (
            <p style={{ color: 'var(--text-muted)', padding: 20 }}>No activity logged yet. Complete lessons to see your timeline!</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14, marginTop: 14 }}>
              {timeline.map((item, idx) => (
                <div
                  key={idx}
                  style={{
                    display: 'flex', gap: 14, alignItems: 'flex-start',
                    padding: 12, borderRadius: 8,
                    background: 'var(--bg-surface)', border: '1px solid var(--border)'
                  }}
                >
                  <div style={{ fontSize: '1.6rem', padding: '4px 6px' }}>{item.icon || '📌'}</div>
                  <div style={{ flex: 1 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <strong style={{ fontSize: '0.92rem', color: 'var(--text-primary)' }}>{item.title}</strong>
                      <span style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                        {item.timestamp ? new Date(item.timestamp).toLocaleString() : ''}
                      </span>
                    </div>
                    <div style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', marginTop: 4 }}>
                      {item.details}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Games View */}
      {activeView === 'games' && (
        <div className="card">
          <h3>🎮 Game Session Breakdown</h3>
          {!stats?.recentGames || stats.recentGames.length === 0 ? (
            <p style={{ color: 'var(--text-muted)', padding: 20 }}>No games recorded yet.</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginTop: 12 }}>
              {stats.recentGames.map((g, idx) => (
                <div
                  key={idx}
                  style={{
                    display: 'flex', justifyContent: 'space-between', alignItems: 'center',
                    padding: '12px 16px', borderRadius: 8,
                    background: 'var(--bg-surface)', border: '1px solid var(--border)'
                  }}
                >
                  <div>
                    <strong style={{ fontSize: '0.92rem' }}>{g.gameType?.replace('_', ' ')}</strong>
                    <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', marginTop: 2 }}>
                      {g.lesson?.title || 'Interactive Lesson'} • {new Date(g.playedAt).toLocaleDateString()}
                    </div>
                  </div>

                  <div style={{ textAlign: 'right' }}>
                    <div style={{ color: g.score >= 80 ? 'var(--green)' : 'var(--accent)', fontWeight: 700 }}>
                      {g.score}% Score ({g.correctAnswers}/{g.totalQuestions})
                    </div>
                    <div style={{ fontSize: '0.76rem', color: 'var(--text-muted)' }}>
                      +{g.xpEarned} XP • +{g.coinsEarned} Coins
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default LearningHistoryPage;
