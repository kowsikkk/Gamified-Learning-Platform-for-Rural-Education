import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import adminService from '../../services/adminService';
import { getAdminAnalytics } from '../../services/analyticsService';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import { getFriendlyErrorMessage } from '../../utils/errorMessages';
import './Admin.css';

const NAV = [
  { to: '/admin/dashboard',     label: 'Dashboard' },
  { to: '/admin/students',      label: 'Students' },
  { to: '/admin/teachers',      label: 'Teachers' },
  { to: '/admin/parents',       label: 'Parents' },
  { to: '/admin/courses',       label: 'Courses' },
  { to: '/admin/content',       label: 'Content' },
  { to: '/admin/gamification',  label: 'Gamification' },
  { to: '/admin/reports',       label: 'Reports' },
];

export function AdminSidebar() {
  const { pathname } = useLocation();
  return (
    <nav className="admin-sidebar">
      {NAV.map(n => (
        <Link key={n.to} to={n.to} className={pathname === n.to ? 'active' : ''}>
          {n.label}
        </Link>
      ))}
    </nav>
  );
}

const AdminDashboard = () => {
  const { isReady, isOnline } = useBackendReadiness();
  const [stats, setStats] = useState(null);
  const [analytics, setAnalytics] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!isOnline || !isReady) return;
    setError('');
    Promise.all([adminService.getDashboard(), getAdminAnalytics()])
      .then(([sRes, aRes]) => {
        setStats(sRes.data.data);
        setAnalytics(aRes.data.data || null);
      })
      .catch(err => setError(getFriendlyErrorMessage(err, 'Failed to load platform analytics.')));
  }, [isOnline, isReady]);

  const cards = stats ? [
    { label: 'Total Students', value: stats.totalStudents ?? 0, color: 'var(--accent)' },
    { label: 'Total Teachers', value: stats.totalTeachers ?? 0, color: 'var(--green)' },
    { label: 'Total Courses',  value: stats.totalCourses ?? 0,  color: 'var(--purple)' },
    { label: 'Total Lessons',  value: stats.totalLessons ?? 0,  color: 'var(--teal, #06b6d4)' },
    { label: 'Games Played',   value: analytics?.totalGamesPlayed ?? 0, color: 'var(--amber)' },
    { label: 'Total Parents',  value: stats.totalParents ?? 0,  color: 'var(--rose)' },
    { label: 'Platform Avg XP', value: `⚡ ${analytics?.averagePlatformXp ?? 0}`, color: 'var(--accent)' },
    { label: 'Avg Score',      value: `${analytics?.averagePlatformScore ?? 0}%`, color: 'var(--green)' },
  ] : [];

  const villageDist = analytics?.villageDistribution || [];
  const schoolDist = analytics?.topPerformingSchools || [];
  const gradeDist = analytics?.gradeDistribution || [];
  const monthlyGrowth = analytics?.monthlyGrowth || [];

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Administrator Dashboard 🛡️</h1>
        <p>Live database analytics, user oversight, and rural deployment coverage</p>
      </div>

      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          {error && <div className="alert alert-error">{error}</div>}
          {!stats && !error ? <div className="loading" /> : stats && (
            <>
              <div className="admin-stats">
                {cards.map(c => (
                  <div key={c.label} className="admin-stat-card">
                    <div className="admin-stat-icon" style={{ background: `${c.color}22` }}>
                      <span style={{ fontSize: '1.2rem' }}>📊</span>
                    </div>
                    <div>
                      <div className="stat-value" style={{ color: c.color }}>{c.value}</div>
                      <div className="stat-label">{c.label}</div>
                    </div>
                  </div>
                ))}
              </div>

              <div className="grid-2" style={{ marginBottom: 24 }}>
                <div className="card">
                  <h3>🏘️ Village Coverage &amp; Enrolment</h3>
                  {villageDist.length === 0 ? (
                    <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>No village enrolment data recorded yet.</p>
                  ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 12 }}>
                      {villageDist.map((v, i) => (
                        <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                          <span>{v.village}</span>
                          <strong style={{ color: 'var(--accent)' }}>{v.students} students</strong>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                <div className="card">
                  <h3>🏫 School Participation</h3>
                  {schoolDist.length === 0 ? (
                    <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>No school participation data recorded yet.</p>
                  ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 12 }}>
                      {schoolDist.map((s, i) => (
                        <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                          <span>{s.school}</span>
                          <strong style={{ color: 'var(--green)' }}>{s.students} students</strong>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>

              <div className="grid-2" style={{ marginBottom: 24 }}>
                <div className="card">
                  <h3>🎓 Grade Distribution</h3>
                  {gradeDist.length === 0 ? (
                    <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>No student grade data recorded yet.</p>
                  ) : gradeDist.map((g, i) => (
                    <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '6px 0', borderBottom: '1px solid var(--border-light)' }}>
                      <span>{g.grade}</span><strong>{g.count}</strong>
                    </div>
                  ))}
                </div>

                <div className="card">
                  <h3>📈 Monthly Registrations</h3>
                  {monthlyGrowth.length === 0 ? (
                    <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>No monthly registration data recorded yet.</p>
                  ) : monthlyGrowth.map((m, i) => (
                    <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '6px 0', borderBottom: '1px solid var(--border-light)' }}>
                      <span>{m.month}</span><strong>{m.activeUsers} student(s)</strong>
                    </div>
                  ))}
                </div>
              </div>

              <div className="card">
                <h3>Quick Administrative Tools</h3>
                <div className="admin-quick-tools">
                  {NAV.slice(1).map(n => (
                    <Link key={n.to} to={n.to} className="btn btn-outline" style={{ justifyContent: 'center' }}>
                      {n.label}
                    </Link>
                  ))}
                </div>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
};

export default AdminDashboard;
