import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { getCourses, getStudents, getStudentClusters } from '../../services/teacherService';
import { getTeacherAnalytics } from '../../services/analyticsService';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import { getFriendlyErrorMessage } from '../../utils/errorMessages';
import './Teacher.css';

const TeacherDashboard = () => {
  const { isReady, isOnline } = useBackendReadiness();
  const [courses, setCourses] = useState([]);
  const [students, setStudents] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [clusters, setClusters] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!isOnline || !isReady) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    Promise.all([
      getCourses(),
      getStudents(),
      getTeacherAnalytics(),
      getStudentClusters(3).catch(() => ({ data: { data: null } }))
    ])
      .then(([c, s, a, cl]) => {
        setCourses(c.data.data || []);
        setStudents(s.data.data || []);
        setAnalytics(a.data.data || null);
        setClusters(cl.data?.data || null);
      })
      .catch(err => setError(getFriendlyErrorMessage(err, 'Failed to load teacher analytics.')))
      .finally(() => setLoading(false));
  }, [isOnline, isReady]);

  if (loading) return <div className="loading">Loading teacher analytics...</div>;

  const avgScore = analytics?.classAverageScore ?? 0;
  const avgTimeSec = analytics?.averageCompletionTimeSeconds ?? 0;
  const avgTimeLabel = avgTimeSec > 0 ? `${Math.round(avgTimeSec / 60)} min` : '—';
  const gameStats = analytics?.gameTypeStats || {};

  return (
    <div className="page">
      <div className="teacher-banner">
        <div>
          <h1>Teacher Dashboard 👨‍🏫</h1>
          <p>Real-time analytics, course management, and weak chapter insights</p>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      <div className="grid-4" style={{ marginBottom: 22 }}>
        <div className="stat-card" style={{ borderTop: '3px solid var(--accent)' }}>
          <div className="stat-value" style={{ color: 'var(--accent)' }}>📚 {courses.length}</div>
          <div className="stat-label">Assigned Courses</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--green)' }}>
          <div className="stat-value" style={{ color: 'var(--green)' }}>🎯 {avgScore}%</div>
          <div className="stat-label">Class Average Score</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--amber)' }}>
          <div className="stat-value" style={{ color: 'var(--amber)' }}>⏱️ {avgTimeLabel}</div>
          <div className="stat-label">Avg Completion Time</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--purple, #a855f7)' }}>
          <div className="stat-value" style={{ color: 'var(--purple, #a855f7)' }}>👨‍🎓 {students.length}</div>
          <div className="stat-label">Authorized Students</div>
        </div>
      </div>

      <div className="grid-2" style={{ marginBottom: 22 }}>
        <div className="card">
          <h3>📊 Chapter Mastery Insights</h3>
          <div style={{ marginBottom: 14 }}>
            <h4 style={{ color: '#10b981', fontSize: '0.88rem', margin: '8px 0 4px 0' }}>🌟 Strong Concepts (&gt;=80% Avg)</h4>
            {analytics?.strongLessons && analytics.strongLessons.length > 0 ? (
              analytics.strongLessons.map((l, i) => (
                <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '6px 0', borderBottom: '1px solid var(--border-light)', fontSize: '0.84rem' }}>
                  <span>{l.title}</span>
                  <strong style={{ color: '#10b981' }}>{l.averageScore}% Avg</strong>
                </div>
              ))
            ) : (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>No chapter mastery data recorded yet.</p>
            )}

            <h4 style={{ color: '#f59e0b', fontSize: '0.88rem', margin: '14px 0 4px 0' }}>⚠️ Weak Chapters Needing Review (&lt;60% Avg)</h4>
            {analytics?.weakLessons && analytics.weakLessons.length > 0 ? (
              analytics.weakLessons.map((l, i) => (
                <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '6px 0', borderBottom: '1px solid var(--border-light)', fontSize: '0.84rem' }}>
                  <span>{l.title}</span>
                  <strong style={{ color: '#ef4444' }}>{l.averageScore}% Avg</strong>
                </div>
              ))
            ) : (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>No weak chapters detected from recorded attempts.</p>
            )}
          </div>
        </div>

        <div className="card">
          <h3>🎮 Mini-Game Engagement Distribution</h3>
          <p style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', marginBottom: 12 }}>
            Actual educational game plays recorded in your assigned courses
          </p>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {Object.entries(gameStats).length > 0 ? (
              Object.entries(gameStats).map(([gType, count]) => (
                <div key={gType} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                  <span style={{ fontWeight: 600, fontSize: '0.85rem' }}>{gType.replace(/_/g, ' ')}</span>
                  <span style={{ color: 'var(--accent)', fontWeight: 700 }}>{count} plays</span>
                </div>
              ))
            ) : (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem', padding: '12px 0' }}>
                No game attempts have been recorded for your courses yet.
              </p>
            )}
          </div>
        </div>
      </div>

      {clusters && (
        <div className="card" style={{ marginBottom: 22 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8, marginBottom: 8 }}>
            <h3 style={{ margin: 0 }}>🔬 K-Means Learning Pattern Clusters (k={clusters.requestedClusters})</h3>
            <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
              {clusters.status === 'INSUFFICIENT_DATA'
                ? 'Insufficient student data'
                : `${clusters.totalStudentsAnalyzed} students • ${clusters.iterationsRun} iterations • ${clusters.converged ? 'Converged' : 'Stopped'}`}
            </span>
          </div>
          <p style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 0, marginBottom: 14 }}>
            ℹ️ {clusters.disclaimer}
          </p>
          {clusters.status === 'INSUFFICIENT_DATA' || !clusters.clusters?.length ? (
            <p style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>
              More student activity records are needed to form meaningful learning pattern clusters.
            </p>
          ) : (
            <div className="grid-3" style={{ gap: 12 }}>
              {clusters.clusters.map(cl => {
                const color = cl.patternLabel.includes('Additional')
                  ? '#f59e0b'
                  : cl.patternLabel.includes('Advanced')
                    ? '#10b981'
                    : '#38bdf8';
                return (
                  <div key={cl.clusterId} style={{ padding: 14, borderRadius: 10, background: 'var(--bg-surface)', border: `1px solid ${color}` }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                      <strong style={{ color, fontSize: '0.9rem' }}>{cl.patternLabel}</strong>
                      <span style={{ fontSize: '0.76rem', fontWeight: 700, color: 'var(--text-primary)' }}>
                        {cl.studentCount} student{cl.studentCount !== 1 ? 's' : ''}
                      </span>
                    </div>
                    <p style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', margin: '0 0 8px' }}>
                      {cl.recommendedAction}
                    </p>
                    {cl.centroidFeatures && (
                      <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 4 }}>
                        <span>Accuracy: <strong>{cl.centroidFeatures.quizAccuracy}%</strong></span>
                        <span>Completion: <strong>{cl.centroidFeatures.lessonCompletionRate}%</strong></span>
                        <span>Games: <strong>{cl.centroidFeatures.gamePerformance}%</strong></span>
                        <span>Consistency: <strong>{cl.centroidFeatures.learningConsistency}%</strong></span>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <h3>Quick Actions</h3>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            <Link to="/teacher/courses" className="btn btn-primary">📚 Manage Courses &amp; Modules</Link>
            <Link to="/teacher/create-course" className="btn btn-outline">➕ Create New Subject Course</Link>
            <Link to="/teacher/create-lesson" className="btn btn-outline">📝 Publish Interactive Lesson</Link>
            <Link to="/teacher/create-quiz" className="btn btn-outline">❓ Create Game Question Bank</Link>
          </div>
        </div>

        <div className="card">
          <h3>Top Performing Students</h3>
          {students.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No students are assigned to your courses yet.</p>
          ) : (
            [...students].sort((a, b) => (b.xp || 0) - (a.xp || 0)).slice(0, 5).map((s, i) => (
              <div key={s.studentId} style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '9px 0', borderBottom: '1px solid var(--border-light)' }}>
                <span style={{ fontWeight: 700, color: 'var(--accent)', width: 24 }}>#{i + 1}</span>
                <div style={{ flex: 1 }}>
                  <div style={{ color: 'var(--text-primary)', fontWeight: 600 }}>{s.name}</div>
                  <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>{s.school || '—'} • Class {s.studentClass || '—'}</div>
                </div>
                <span style={{ color: 'var(--accent)', fontWeight: 600 }}>⚡ {s.xp}</span>
                <span style={{ color: 'var(--purple, #a855f7)', fontSize: '0.85rem' }}>Lv.{s.level}</span>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};

export default TeacherDashboard;
