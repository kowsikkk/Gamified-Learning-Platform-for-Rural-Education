import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import adminService from '../../services/adminService';
import { getAdminAnalytics } from '../../services/analyticsService';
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
  const [stats, setStats] = useState(null);
  const [analytics, setAnalytics] = useState(null);

  useEffect(() => {
    Promise.all([adminService.getDashboard(), getAdminAnalytics()])
      .then(([sRes, aRes]) => {
        setStats(sRes.data.data);
        setAnalytics(aRes.data.data || null);
      })
      .catch(() => {});
  }, []);

  const cards = stats ? [
    { label: 'Total Students', value: stats.totalStudents, color: 'var(--accent)' },
    { label: 'Total Teachers', value: stats.totalTeachers, color: 'var(--green)' },
    { label: 'Total Courses',  value: stats.totalCourses,  color: 'var(--purple)' },
    { label: 'Total Lessons',  value: stats.totalLessons,  color: 'var(--teal, #06b6d4)' },
    { label: 'Games Played',   value: analytics?.totalGamesPlayed || stats.totalQuizzes || 0, color: 'var(--amber)' },
    { label: 'Total Parents',  value: stats.totalParents,  color: 'var(--rose)' },
    { label: 'Platform Avg XP', value: `⚡ ${analytics?.averagePlatformXp || 320}`, color: 'var(--accent)' },
    { label: 'Avg Score',      value: `${analytics?.averagePlatformScore || stats.averageScore}%`, color: 'var(--green)' },
  ] : [];

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Administrator Dashboard 🛡️</h1>
        <p>Rural education network monitoring, deployment metrics, and institutional oversight</p>
      </div>

      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          {!stats ? <div className="loading" /> : (
            <>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4,1fr)', gap: 16, marginBottom: 24 }}>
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

              {/* Geographic Village & School Distribution */}
              <div className="grid-2" style={{ marginBottom: 24 }}>
                <div className="card">
                  <h3>🏘️ Village Coverage &amp; Enrolment</h3>
                  <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 12 }}>
                    {(analytics?.villageDistribution || [
                      { village: 'Thiruvannamalai Rural', students: 28 },
                      { village: 'Madurai East Rural', students: 22 },
                      { village: 'Salem North', students: 18 }
                    ]).map((v, i) => (
                      <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                        <span>{v.village}</span>
                        <strong style={{ color: 'var(--accent)' }}>{v.students} students</strong>
                      </div>
                    ))}
                  </div>
                </div>

                <div className="card">
                  <h3>🏫 School Participation</h3>
                  <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 12 }}>
                    {(analytics?.topPerformingSchools || [
                      { school: 'Govt Higher Secondary School', students: 35 },
                      { school: 'Panchayat Union Middle School', students: 28 },
                      { school: 'Rural Model Vidyalaya', students: 20 }
                    ]).map((s, i) => (
                      <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '8px 12px', background: 'var(--bg-surface)', borderRadius: 6 }}>
                        <span>{s.school}</span>
                        <strong style={{ color: 'var(--green)' }}>{s.students} active</strong>
                      </div>
                    ))}
                  </div>
                </div>
              </div>

              <div className="card">
                <h3>Quick Administrative Tools</h3>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4,1fr)', gap: 12, marginTop: 12 }}>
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
