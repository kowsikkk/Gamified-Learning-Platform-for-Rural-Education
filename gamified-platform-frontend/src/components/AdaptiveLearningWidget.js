import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { getAdaptiveOverview, getStudentAnalytics } from '../services/studentService';

const ACTION_META = {
  ADVANCE_CHALLENGE:   { label: 'Ready to Advance', color: '#10b981', icon: '🚀' },
  PRACTICE_EASIER:     { label: 'Foundation Practice', color: '#f59e0b', icon: '🧩' },
  MAINTAIN_AND_REVISE: { label: 'Revise & Stabilize', color: '#38bdf8', icon: '🔁' },
  START_FOUNDATION:    { label: 'Start Easy', color: '#8b5cf6', icon: '🌱' }
};

const AdaptiveLearningWidget = () => {
  const [items, setItems] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.allSettled([getAdaptiveOverview(), getStudentAnalytics()])
      .then(([adaptRes, anRes]) => {
        if (adaptRes.status === 'fulfilled') setItems(adaptRes.value.data?.data || []);
        if (anRes.status === 'fulfilled') setAnalytics(anRes.value.data?.data || null);
      })
      .finally(() => setLoading(false));
  }, []);

  if (loading) return null;
  if (!analytics && items.length === 0) return null;

  const learningMins = analytics?.learningTimeSeconds
    ? Math.max(1, Math.round(analytics.learningTimeSeconds / 60))
    : 0;

  return (
    <div className="card" style={{ marginBottom: 20 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 14 }}>
        <div>
          <h3 style={{ margin: 0 }}>🧠 Adaptive Learning &amp; BKT Topic Mastery</h3>
          <span style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
            Probabilistic Bayesian Knowledge Tracing • Prior parameters configured (not corpus-fitted)
          </span>
        </div>
        {analytics && (
          <div style={{ display: 'flex', gap: 12, fontSize: '0.82rem', color: 'var(--text-secondary)', flexWrap: 'wrap' }}>
            <span>Accuracy: <strong style={{ color: 'var(--green)' }}>{analytics.quizAccuracy ?? 0}%</strong></span>
            <span>Completion: <strong style={{ color: 'var(--accent)' }}>{analytics.gameCompletionRate ?? 0}%</strong></span>
            <span>Time: <strong style={{ color: 'var(--amber)' }}>{learningMins} min</strong></span>
          </div>
        )}
      </div>

      {items.length === 0 ? (
        <p style={{ color: 'var(--text-muted)', fontSize: '0.86rem' }}>
          Complete a lesson quiz or mini-game to unlock probabilistic BKT mastery tracking and adaptive difficulty guidance.
        </p>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          {items.slice(0, 4).map(rec => {
            const meta = ACTION_META[rec.action] || ACTION_META.MAINTAIN_AND_REVISE;
            const masteryPct = rec.masteryProbability !== undefined && rec.masteryProbability !== null
              ? Math.round(rec.masteryProbability * 100)
              : null;
            return (
              <div
                key={rec.lessonId}
                style={{
                  padding: '12px 14px',
                  borderRadius: 10,
                  background: 'var(--bg-surface)',
                  border: '1px solid var(--border)'
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8 }}>
                  <strong style={{ fontSize: '0.92rem', color: 'var(--text-primary)' }}>
                    {meta.icon} {rec.lessonTitle}
                  </strong>
                  <span style={{
                    fontSize: '0.74rem',
                    fontWeight: 700,
                    padding: '3px 10px',
                    borderRadius: 99,
                    border: `1px solid ${meta.color}`,
                    color: meta.color
                  }}>
                    {meta.label} • {rec.recommendedDifficulty}
                  </span>
                </div>
                {masteryPct !== null && (
                  <div style={{ marginTop: 8 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.74rem', color: 'var(--text-secondary)', marginBottom: 4 }}>
                      <span>BKT Mastery Probability P(L): <strong style={{ color: meta.color }}>{masteryPct}%</strong></span>
                      <span>{rec.observationCount ?? 0} observation(s)</span>
                    </div>
                    <div className="progress-bar-wrap" style={{ height: 6 }}>
                      <div className="progress-bar-fill" style={{ width: `${masteryPct}%`, background: meta.color }} />
                    </div>
                  </div>
                )}
                <p style={{ margin: '6px 0 0', fontSize: '0.82rem', color: 'var(--text-secondary)' }}>
                  {rec.explanation}
                </p>
                {Array.isArray(rec.alternativePractice) && rec.alternativePractice.length > 0 && (
                  <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginTop: 8 }}>
                    {rec.alternativePractice.map(alt => (
                      <Link
                        key={alt.lessonId}
                        to={`/student/quiz/${alt.lessonId}`}
                        state={{ lessonName: alt.title }}
                        className="btn btn-outline"
                        style={{ padding: '4px 10px', fontSize: '0.75rem' }}
                      >
                        Try: {alt.title} ({alt.difficulty})
                      </Link>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default AdaptiveLearningWidget;
