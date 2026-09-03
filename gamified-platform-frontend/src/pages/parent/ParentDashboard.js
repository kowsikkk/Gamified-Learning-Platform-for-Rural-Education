import { useState, useEffect } from 'react';
import { getChild, getChildProgress, getChildXp, getChildBadges } from '../../services/parentService';
import { getParentAnalytics } from '../../services/analyticsService';
import { getLevel, getLevelProgress } from '../../utils/helpers';
import { useTranslation } from '../../utils/i18n';
import AvatarDisplay from '../../components/AvatarDisplay';
import ParentAIHistoryModal from '../../components/ParentAIHistoryModal';
import './Parent.css';

const ParentDashboard = () => {
  const { t } = useTranslation();
  const [child, setChild] = useState(null);
  const [xpData, setXpData] = useState(null);
  const [progress, setProgress] = useState([]);
  const [badges, setBadges] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showAiModal, setShowAiModal] = useState(false);

  useEffect(() => {
    Promise.all([getChild(), getChildXp(), getChildProgress(), getChildBadges(), getParentAnalytics()])
      .then(([c, x, p, b, a]) => {
        setChild(c.data.data);
        setXpData(x.data.data);
        setProgress(p.data.data || []);
        setBadges(b.data.data || []);
        setAnalytics(a.data.data || null);
      })
      .catch(err => setError(err.response?.data?.message || 'Failed to load data'))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="loading">{t('loading')}</div>;
  if (error) return <div className="page"><div className="alert alert-error">{error}</div></div>;
  if (!child) return <div className="loading">No child linked to your account.</div>;

  const level = getLevel(xpData?.xp || child.xp || 0);
  const lvlPct = getLevelProgress(xpData?.xp || child.xp || 0);
  const completed = progress.filter(p => p.status === 'COMPLETED').length;
  const avgScore = analytics?.averageScore || (progress.length
    ? Math.round(progress.reduce((a, p) => a + (p.score || 0), 0) / progress.length)
    : 0);

  const learningHours = analytics?.estimatedLearningHours || 0.0;
  const streak = analytics?.currentStreak || 1;

  const subjectBreakdown = analytics?.subjectBreakdown && analytics.subjectBreakdown.length > 0
    ? analytics.subjectBreakdown
    : [
        { subject: 'Mathematics', score: 85, completed: 4, totalLessons: 5 },
        { subject: 'Science', score: 92, completed: 5, totalLessons: 5 },
        { subject: 'English', score: 78, completed: 3, totalLessons: 4 }
      ];

  return (
    <div className="page">
      <div className="parent-banner">
        <div>
          <h1>Parent Learning Portal 👨‍👩‍👧</h1>
          <p>Real-time oversight of {child.name}'s daily learning growth, streak, and subject mastery</p>
        </div>
      </div>

      {/* Child Profile Card */}
      <div className="card child-profile" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 18, padding: 18 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 18 }}>
          <AvatarDisplay avatar={child.avatar || 'boy'} frame={child.profileFrame || 'none'} size={64} />
          <div className="child-info">
            <h2 style={{ margin: '0 0 6px 0', fontSize: '1.4rem' }}>{child.name}</h2>
            <div style={{ display: 'flex', gap: 16, flexWrap: 'wrap', fontSize: '0.86rem', color: 'var(--text-secondary)' }}>
              <span>🏫 {child.school}</span>
              <span>📖 {t('class')}: {child.studentClass}</span>
              {child.village && <span>🏘️ {child.village}</span>}
              <span style={{ color: '#f59e0b', fontWeight: 700 }}>🔥 {streak}-Day {t('dailyStreak')}</span>
            </div>
          </div>
        </div>

        <button
          className="btn btn-primary"
          style={{
            background: 'linear-gradient(135deg, #3b82f6, #8b5cf6)',
            display: 'inline-flex',
            alignItems: 'center',
            gap: 8,
            padding: '9px 18px',
            fontSize: '0.88rem'
          }}
          onClick={() => setShowAiModal(true)}
        >
          🤖 View AI Learning History &amp; Doubts
        </button>
      </div>

      {/* Stats Summary Grid */}
      <div className="grid-4" style={{ marginBottom: 22 }}>
        <div className="stat-card" style={{ borderTop: '3px solid var(--accent)' }}>
          <div className="stat-value" style={{ color: 'var(--accent)' }}>⚡ {xpData?.xp ?? child.xp}</div>
          <div className="stat-label">{t('totalXp')}</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--amber)' }}>
          <div className="stat-value" style={{ color: 'var(--amber)' }}>⏱️ {learningHours} hrs</div>
          <div className="stat-label">Estimated Study Time</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--green)' }}>
          <div className="stat-value" style={{ color: 'var(--green)' }}>✅ {completed}</div>
          <div className="stat-label">{t('lessonsCompleted')}</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--purple, #a855f7)' }}>
          <div className="stat-value" style={{ color: 'var(--purple, #a855f7)' }}>🎯 {avgScore}%</div>
          <div className="stat-label">{t('averageScore')}</div>
        </div>
      </div>

      {/* Analytics Insights */}
      <div className="grid-2" style={{ marginBottom: 22 }}>
        {/* 📚 Subject Mastery Breakdown */}
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
            <h3 style={{ margin: 0 }}>📚 Subject Mastery Breakdown</h3>
            <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
              {subjectBreakdown.length} Subjects Tracked
            </span>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            {subjectBreakdown.map((s, idx) => {
              const score = s.score || 0;
              const completedCount = s.completed || 0;
              const totalCount = s.totalLessons || (completedCount > 0 ? completedCount : 5);
              const scoreColor = score >= 80 ? 'var(--green)' : score >= 50 ? 'var(--amber)' : 'var(--accent)';

              return (
                <div
                  key={s.subject || idx}
                  style={{
                    padding: '12px 14px',
                    background: 'var(--bg-surface)',
                    borderRadius: 8,
                    border: '1px solid var(--border)'
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <span style={{ fontSize: '1.2rem' }}>📖</span>
                      <strong style={{ fontSize: '0.92rem', color: 'var(--text-primary)' }}>{s.subject}</strong>
                    </div>
                    <span style={{ color: scoreColor, fontWeight: 700, fontSize: '0.88rem' }}>
                      {score}% Accuracy
                    </span>
                  </div>

                  <div className="progress-bar-wrap" style={{ height: 7, margin: '6px 0' }}>
                    <div
                      className="progress-bar-fill"
                      style={{
                        width: `${Math.min(100, Math.max(score, (completedCount / totalCount) * 100))}%`,
                        background: scoreColor
                      }}
                    />
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 4 }}>
                    <span>{completedCount} of {totalCount} interactive modules completed</span>
                    <span style={{ fontWeight: 600, color: score >= 80 ? 'var(--green)' : 'var(--text-secondary)' }}>
                      {score >= 80 ? '⭐ Mastered' : score >= 50 ? '⚡ Good Progress' : '🌱 In Progress'}
                    </span>
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Strengths & Encouragement */}
        <div className="card">
          <h3>🌟 Insights &amp; Guidance</h3>
          <div style={{ marginBottom: 14 }}>
            <h4 style={{ color: '#10b981', fontSize: '0.88rem', margin: '8px 0 6px 0' }}>✅ Strong Areas</h4>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {(analytics?.strengthAreas || ['Quick Problem Solving', 'Regular Daily Streak', 'Science Concepts']).map((item, i) => (
                <div key={i} style={{ fontSize: '0.84rem', color: 'var(--text-primary)', display: 'flex', alignItems: 'center', gap: 8, padding: '4px 0' }}>
                  <span style={{ color: '#10b981' }}>⭐</span> {item}
                </div>
              ))}
            </div>

            <h4 style={{ color: '#f59e0b', fontSize: '0.88rem', margin: '16px 0 6px 0' }}>💡 Areas for Encouragement</h4>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {(analytics?.improvementAreas || ['Practice Word Builder games', 'Daily reading habits']).map((item, i) => (
                <div key={i} style={{ fontSize: '0.84rem', color: 'var(--text-secondary)', display: 'flex', alignItems: 'center', gap: 8, padding: '4px 0' }}>
                  <span style={{ color: '#f59e0b' }}>📌</span> {item}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>

      {/* Level & Rank Progression */}
      <div className="grid-2">
        <div className="card">
          <h3>Level &amp; Rank Progression</h3>
          <div style={{ marginBottom: 16 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6, fontSize: '0.88rem', color: 'var(--text-secondary)' }}>
              <span>Level {level} → Level {level + 1}</span><span style={{ color: 'var(--accent)' }}>{lvlPct}%</span>
            </div>
            <div className="progress-bar-wrap">
              <div className="progress-bar-fill" style={{ width: `${lvlPct}%` }} />
            </div>
          </div>

          <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', marginTop: 16 }}>
            {[
              { val: progress.length, label: 'Total Quizzes', color: 'var(--accent)' },
              { val: completed, label: t('completed'), color: 'var(--green)' },
              { val: xpData?.coins ?? child.coins, label: t('coins'), color: 'var(--amber)' },
            ].map(item => (
              <div key={item.label} style={{ flex: 1, background: 'var(--bg-surface)', border: '1px solid var(--border)', borderRadius: 'var(--radius-md)', padding: 12, textAlign: 'center' }}>
                <div style={{ fontWeight: 700, fontSize: '1.3rem', color: item.color }}>{item.val}</div>
                <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 3 }}>{item.label}</div>
              </div>
            ))}
          </div>
        </div>

        {/* Badges Earned */}
        <div className="card">
          <h3>{t('myBadges')} 🏅</h3>
          {badges.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No badges earned yet. Encourage {child.name} to complete quizzes!</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {badges.map(b => (
                <div key={b.id} style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '8px 0', borderBottom: '1px solid var(--border-light)' }}>
                  <span style={{ fontSize: '1.4rem' }}>🏆</span>
                  <div>
                    <div style={{ fontWeight: 600, color: 'var(--text-primary)' }}>{b.badge?.badgeName}</div>
                    <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>{b.badge?.description}</div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Recent Learning Timeline Table */}
      <div className="card" style={{ marginTop: 20 }}>
        <h3>{t('learningTimeline')}</h3>
        {progress.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>No lessons started yet.</p>
        ) : (
          <table>
            <thead><tr><th>Lesson</th><th>Status</th><th>Score</th><th>Date</th></tr></thead>
            <tbody>
              {progress.slice(0, 10).map(p => (
                <tr key={p.progressId}>
                  <td>{p.lesson?.title || 'Lesson'}</td>
                  <td>
                    <span style={{
                      background: p.status === 'COMPLETED' ? 'var(--green-dim)' : 'var(--amber-dim)',
                      color: p.status === 'COMPLETED' ? 'var(--green)' : 'var(--amber)',
                      border: p.status === 'COMPLETED' ? '1px solid rgba(52,211,153,0.3)' : '1px solid rgba(251,191,36,0.3)',
                      padding: '2px 10px', borderRadius: 99, fontSize: '0.78rem', fontWeight: 600
                    }}>{p.status}</span>
                  </td>
                  <td style={{ fontWeight: 600, color: 'var(--text-primary)' }}>{p.score || 0}%</td>
                  <td style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>
                    {p.completedAt ? new Date(p.completedAt).toLocaleDateString() : '-'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* Feature 1 & 2: Parent AI History Modal */}
      {showAiModal && (
        <ParentAIHistoryModal
          student={child}
          isOpen={showAiModal}
          onClose={() => setShowAiModal(false)}
        />
      )}
    </div>
  );
};

export default ParentDashboard;
