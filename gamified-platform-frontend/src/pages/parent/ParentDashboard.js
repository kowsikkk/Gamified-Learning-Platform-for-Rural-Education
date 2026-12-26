import { useState, useEffect, useCallback } from 'react';
import { getChildren, getChild, getChildProgress, getChildXp, getChildBadges, getChildMastery } from '../../services/parentService';
import { getParentAnalytics } from '../../services/analyticsService';
import { getLevel, getLevelProgress } from '../../utils/helpers';
import { useTranslation } from '../../utils/i18n';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import { getFriendlyErrorMessage } from '../../utils/errorMessages';
import AvatarDisplay from '../../components/AvatarDisplay';
import ParentAIHistoryModal from '../../components/ParentAIHistoryModal';
import './Parent.css';

const ParentDashboard = () => {
  const { t } = useTranslation();
  const { isReady, isOnline } = useBackendReadiness();
  const [children, setChildren] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [child, setChild] = useState(null);
  const [xpData, setXpData] = useState(null);
  const [progress, setProgress] = useState([]);
  const [badges, setBadges] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [mastery, setMastery] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showAiModal, setShowAiModal] = useState(false);

  const loadChildData = useCallback(async (studentId = null) => {
    setLoading(true);
    setError('');
    try {
      const [c, x, p, b, a, m] = await Promise.all([
        getChild(studentId),
        getChildXp(studentId),
        getChildProgress(studentId),
        getChildBadges(studentId),
        getParentAnalytics(studentId),
        getChildMastery(studentId).catch(() => ({ data: { data: [] } }))
      ]);
      setChild(c.data.data);
      setXpData(x.data.data);
      setProgress(p.data.data || []);
      setBadges(b.data.data || []);
      setAnalytics(a.data.data || null);
      setMastery(m.data?.data || []);
    } catch (err) {
      setError(getFriendlyErrorMessage(err, 'Failed to load child learning data.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!isOnline || !isReady) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    getChildren()
      .then(res => {
        const list = res.data?.data || [];
        setChildren(list);
        if (list.length > 0) {
          setSelectedId(list[0].studentId);
          loadChildData(list[0].studentId);
        } else {
          setLoading(false);
        }
      })
      .catch(err => {
        setError(getFriendlyErrorMessage(err, 'Failed to load linked children.'));
        setLoading(false);
      });
  }, [loadChildData, isOnline, isReady]);

  const handleSelectChild = (id) => {
    const numericId = Number(id);
    setSelectedId(numericId);
    loadChildData(numericId);
  };

  if (loading) return <div className="loading">{t('loading')}</div>;
  if (error) return <div className="page"><div className="alert alert-error">{error}</div></div>;
  if (!child && (!isOnline || !isReady)) return (
    <div className="page">
      <div className="card" style={{ textAlign: 'center', padding: 36 }}>
        <h3>{isOnline ? t('backendStartingTitle') : t('offlineMode')}</h3>
        <p style={{ color: 'var(--text-secondary)', margin: 0 }}>
          {t('serverWakingDisabledHint')}
        </p>
      </div>
    </div>
  );
  if (!child) return (
    <div className="page">
      <div className="card" style={{ textAlign: 'center', padding: 40 }}>
        <h2>No Verified Child Linked</h2>
        <p style={{ color: 'var(--text-muted)' }}>
          Please confirm the verification email link sent to your address when your child registered.
        </p>
      </div>
    </div>
  );

  const level = getLevel(xpData?.xp || child.xp || 0);
  const lvlPct = getLevelProgress(xpData?.xp || child.xp || 0);
  const completed = progress.filter(p => p.status === 'COMPLETED').length;
  const avgScore = analytics?.averageScore ?? 0;
  const learningHours = analytics?.estimatedLearningHours ?? 0;
  const streak = analytics?.currentStreak ?? 0;
  const subjectBreakdown = analytics?.subjectBreakdown || [];
  const strengthAreas = analytics?.strengthAreas || [];
  const improvementAreas = analytics?.improvementAreas || [];
  const weeklyProgress = analytics?.weeklyProgress || [];

  return (
    <div className="page">
      <div className="parent-banner" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12 }}>
        <div>
          <h1>Parent Learning Portal 👨‍👩‍👧</h1>
          <p>Real database-driven oversight of {child.name}'s daily learning growth and subject mastery</p>
        </div>
        {children.length > 1 && (
          <select
            aria-label="Select Child"
            value={selectedId || child.studentId}
            onChange={e => handleSelectChild(e.target.value)}
            style={{ padding: '8px 12px', borderRadius: 8, border: '1px solid var(--border)', background: 'var(--bg-card)', color: 'var(--text-primary)' }}
          >
            {children.map(ch => (
              <option key={ch.studentId} value={ch.studentId}>{ch.name} (Class {ch.studentClass})</option>
            ))}
          </select>
        )}
      </div>

      <div className="card child-profile" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 18, padding: 18 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 18 }}>
          <AvatarDisplay avatar={child.avatar || 'boy'} frame={child.profileFrame || 'none'} size={64} />
          <div className="child-info">
            <h2 style={{ margin: '0 0 6px 0', fontSize: '1.4rem' }}>{child.name}</h2>
            <div style={{ display: 'flex', gap: 16, flexWrap: 'wrap', fontSize: '0.86rem', color: 'var(--text-secondary)' }}>
              <span>🏫 {child.school || '—'}</span>
              <span>📖 {t('class')}: {child.studentClass || '—'}</span>
              {child.village && <span>🏘️ {child.village}</span>}
              <span style={{ color: '#f59e0b', fontWeight: 700 }}>🔥 {streak}-Day {t('dailyStreak')}</span>
            </div>
          </div>
        </div>

        <button
          className="btn btn-primary"
          style={{ background: 'linear-gradient(135deg, #3b82f6, #8b5cf6)', display: 'inline-flex', alignItems: 'center', gap: 8, padding: '9px 18px', fontSize: '0.88rem' }}
          onClick={() => setShowAiModal(true)}
        >
          🤖 View AI Learning History &amp; Doubts
        </button>
      </div>

      <div className="grid-4" style={{ marginBottom: 22 }}>
        <div className="stat-card" style={{ borderTop: '3px solid var(--accent)' }}>
          <div className="stat-value" style={{ color: 'var(--accent)' }}>⚡ {xpData?.xp ?? child.xp}</div>
          <div className="stat-label">{t('totalXp')}</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--amber)' }}>
          <div className="stat-value" style={{ color: 'var(--amber)' }}>⏱️ {learningHours} hrs</div>
          <div className="stat-label">Recorded Study Time</div>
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

      <div className="grid-2" style={{ marginBottom: 22 }}>
        <div className="card">
          <h3>📚 Subject Mastery Breakdown</h3>
          {subjectBreakdown.length === 0 ? (
            <p style={{ color: 'var(--text-muted)', fontSize: '0.86rem' }}>No subject courses available for this grade yet.</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              {subjectBreakdown.map((s, idx) => {
                const score = s.score || 0;
                const completedCount = s.completed || 0;
                const totalCount = s.totalLessons || 0;
                const pct = totalCount > 0 ? Math.min(100, Math.round((completedCount / totalCount) * 100)) : 0;
                const scoreColor = score >= 80 ? 'var(--green)' : score >= 50 ? 'var(--amber)' : 'var(--accent)';
                return (
                  <div key={s.subject || idx} style={{ padding: '12px 14px', background: 'var(--bg-surface)', borderRadius: 8, border: '1px solid var(--border)' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                      <strong style={{ fontSize: '0.92rem', color: 'var(--text-primary)' }}>📖 {s.subject}</strong>
                      <span style={{ color: scoreColor, fontWeight: 700, fontSize: '0.88rem' }}>{score}% Avg</span>
                    </div>
                    <div className="progress-bar-wrap" style={{ height: 7, margin: '6px 0' }}>
                      <div className="progress-bar-fill" style={{ width: `${pct}%`, background: scoreColor }} />
                    </div>
                    <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                      {completedCount} of {totalCount} modules completed
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        <div className="card">
          <h3>🌟 Insights &amp; Guidance</h3>
          <h4 style={{ color: '#10b981', fontSize: '0.88rem', margin: '8px 0 6px 0' }}>✅ Strong Areas</h4>
          {strengthAreas.length === 0 ? (
            <p style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>Complete more lessons to reveal strength areas.</p>
          ) : strengthAreas.map((item, i) => (
            <div key={i} style={{ fontSize: '0.84rem', color: 'var(--text-primary)', padding: '4px 0' }}>⭐ {item}</div>
          ))}

          <h4 style={{ color: '#f59e0b', fontSize: '0.88rem', margin: '16px 0 6px 0' }}>💡 Areas for Encouragement</h4>
          {improvementAreas.length === 0 ? (
            <p style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>No specific improvement alerts right now.</p>
          ) : improvementAreas.map((item, i) => (
            <div key={i} style={{ fontSize: '0.84rem', color: 'var(--text-secondary)', padding: '4px 0' }}>📌 {item}</div>
          ))}
        </div>
      </div>

      {mastery.length > 0 && (
        <div className="card" style={{ marginBottom: 20 }}>
          <h3>🧠 Topic Mastery Progress (BKT Estimate)</h3>
          <p style={{ fontSize: '0.76rem', color: 'var(--text-muted)', marginTop: 0, marginBottom: 12 }}>
            Estimated probability your child has mastered each topic based on verified quiz answers (uses initial configured prior assumptions).
          </p>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {mastery.slice(0, 5).map(m => {
              const pct = Math.round((m.masteryProbability || 0) * 100);
              const color = pct >= 80 ? 'var(--green)' : pct >= 45 ? '#38bdf8' : 'var(--amber)';
              return (
                <div key={m.lessonId} style={{ padding: '10px 12px', background: 'var(--bg-surface)', borderRadius: 8, border: '1px solid var(--border)' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.86rem', fontWeight: 600, marginBottom: 4 }}>
                    <span>{m.lessonTitle}</span>
                    <span style={{ color }}>{pct}% Mastery • Next: {m.recommendedDifficulty}</span>
                  </div>
                  <div className="progress-bar-wrap" style={{ height: 6 }}>
                    <div className="progress-bar-fill" style={{ width: `${pct}%`, background: color }} />
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {weeklyProgress.length > 0 && (
        <div className="card" style={{ marginBottom: 20 }}>
          <h3>📅 Last 7 Days Activity</h3>
          <div className="parent-weekly-grid">
            {weeklyProgress.map(d => (
              <div key={d.date || d.day} style={{ padding: '10px 6px', background: 'var(--bg-surface)', borderRadius: 8, border: '1px solid var(--border)' }}>
                <div style={{ fontSize: '0.78rem', fontWeight: 700, color: 'var(--text-secondary)' }}>{d.day}</div>
                <div style={{ fontSize: '0.95rem', fontWeight: 700, color: 'var(--accent)', margin: '4px 0' }}>{d.xp} XP</div>
                <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>{d.lessons} lesson(s)</div>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <h3>Level &amp; Rank Progression</h3>
          <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6, fontSize: '0.88rem', color: 'var(--text-secondary)' }}>
            <span>Level {level} → Level {level + 1}</span><span style={{ color: 'var(--accent)' }}>{lvlPct}%</span>
          </div>
          <div className="progress-bar-wrap">
            <div className="progress-bar-fill" style={{ width: `${lvlPct}%` }} />
          </div>
        </div>

        <div className="card">
          <h3>{t('myBadges')} 🏅</h3>
          {badges.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No badges earned yet.</p>
          ) : (
            badges.map(b => (
              <div key={b.id} style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '8px 0', borderBottom: '1px solid var(--border-light)' }}>
                <span style={{ fontSize: '1.4rem' }}>🏆</span>
                <div>
                  <div style={{ fontWeight: 600 }}>{b.badge?.badgeName}</div>
                  <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>{b.badge?.description}</div>
                </div>
              </div>
            ))
          )}
        </div>
      </div>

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
