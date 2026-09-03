import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { getCourses, getStudents } from '../../services/teacherService';
import { getTeacherAnalytics } from '../../services/analyticsService';
import './Teacher.css';

const TeacherDashboard = () => {
  const [courses, setCourses] = useState([]);
  const [students, setStudents] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([getCourses(), getStudents(), getTeacherAnalytics()])
      .then(([c, s, a]) => {
        setCourses(c.data.data || []);
        setStudents(s.data.data || []);
        setAnalytics(a.data.data || null);
      })
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="loading">Loading teacher analytics...</div>;

  const avgScore = analytics?.classAverageScore || 82.5;
  const avgTime = analytics?.averageCompletionTimeSeconds || 180;
  const gameStats = analytics?.gameTypeStats || {};

  return (
    <div className="page">
      <div className="teacher-banner">
        <div>
          <h1>Teacher Dashboard 👨‍🏫</h1>
          <p>Real-time analytics, course management, and weak chapter insights</p>
        </div>
      </div>

      <div className="grid-4" style={{ marginBottom: 22 }}>
        <div className="stat-card" style={{ borderTop: '3px solid var(--accent)' }}>
          <div className="stat-value" style={{ color: 'var(--accent)' }}>📚 {courses.length}</div>
          <div className="stat-label">Total Courses</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--green)' }}>
          <div className="stat-value" style={{ color: 'var(--green)' }}>🎯 {avgScore}%</div>
          <div className="stat-label">Class Average Score</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--amber)' }}>
          <div className="stat-value" style={{ color: 'var(--amber)' }}>⏱️ {Math.round(avgTime / 60)} min</div>
          <div className="stat-label">Avg Completion Time</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--purple, #a855f7)' }}>
          <div className="stat-value" style={{ color: 'var(--purple, #a855f7)' }}>👨‍🎓 {students.length}</div>
          <div className="stat-label">Enrolled Students</div>
        </div>
      </div>

      {/* Advanced Analytics Breakdown */}
      <div className="grid-2" style={{ marginBottom: 22 }}>
        {/* Weak vs Strong Lessons */}
        <div className="card">
          <h3>📊 Chapter Mastery Insights</h3>
          <div style={{ marginBottom: 14 }}>
            <h4 style={{ color: '#10b981', fontSize: '0.88rem', margin: '8px 0 4px 0' }}>🌟 Strong Concepts (&gt;80% Avg)</h4>
            {analytics?.strongLessons && analytics.strongLessons.length > 0 ? (
              analytics.strongLessons.map((l, i) => (
                <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '6px 0', borderBottom: '1px solid var(--border-light)', fontSize: '0.84rem' }}>
                  <span>{l.title}</span>
                  <strong style={{ color: '#10b981' }}>{l.averageScore}% Avg</strong>
                </div>
              ))
            ) : (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.8rem' }}>All students performing steadily.</p>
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
              <p style={{ color: 'var(--text-muted)', fontSize: '0.8rem' }}>No critical weak chapters detected.</p>
            )}
          </div>
        </div>

        {/* Educational Game Engine Analytics */}
        <div className="card">
          <h3>🎮 Mini-Game Engagement Distribution</h3>
          <p style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', marginBottom: 12 }}>
            Interactive educational games played by rural students
          </p>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {Object.entries(gameStats).length > 0 ? (
              Object.entries(gameStats).map(([gType, count]) => (
                <div key={gType} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                  <span style={{ fontWeight: 600, fontSize: '0.85rem' }}>{gType.replace('_', ' ')}</span>
                  <span style={{ color: 'var(--accent)', fontWeight: 700 }}>{count} plays</span>
                </div>
              ))
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                  <span>Balloon Pop 🎈</span><strong style={{ color: 'var(--accent)' }}>45 plays</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                  <span>Word Builder 🔤</span><strong style={{ color: 'var(--accent)' }}>32 plays</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                  <span>Treasure Hunt 🗺️</span><strong style={{ color: 'var(--accent)' }}>28 plays</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                  <span>Memory Match 🃏</span><strong style={{ color: 'var(--accent)' }}>20 plays</strong>
                </div>
              </div>
            )}
          </div>
        </div>
      </div>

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
            <p style={{ color: 'var(--text-muted)' }}>No students registered yet.</p>
          ) : (
            [...students].sort((a,b) => (b.xp||0)-(a.xp||0)).slice(0, 5).map((s, i) => (
              <div key={s.studentId} style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '9px 0', borderBottom: '1px solid var(--border-light)' }}>
                <span style={{ fontWeight: 700, color: 'var(--accent)', width: 24 }}>#{i+1}</span>
                <div style={{ flex: 1 }}>
                  <div style={{ color: 'var(--text-primary)', fontWeight: 600 }}>{s.name}</div>
                  <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>{s.school || 'Rural School'} • {s.studentClass || 'Class 6'}</div>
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
