import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import adminService from '../../services/adminService';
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

  useEffect(() => {
    adminService.getDashboard().then(r => setStats(r.data.data)).catch(() => {});
  }, []);

  const cards = stats ? [
    { label: 'Total Students', value: stats.totalStudents, color: 'var(--accent)' },
    { label: 'Total Teachers', value: stats.totalTeachers, color: 'var(--green)' },
    { label: 'Total Courses',  value: stats.totalCourses,  color: 'var(--purple)' },
    { label: 'Total Quizzes',  value: stats.totalQuizzes,  color: 'var(--amber)' },
    { label: 'Total Lessons',  value: stats.totalLessons,  color: 'var(--teal)' },
    { label: 'Total Parents',  value: stats.totalParents,  color: 'var(--rose)' },
    { label: 'Avg Score',      value: `${stats.averageScore}%`, color: 'var(--accent)' },
  ] : [];

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Admin Dashboard</h1>
        <p>Platform overview and management</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          {!stats ? <div className="loading" /> : (
            <>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4,1fr)', gap: 16, marginBottom: 28 }}>
                {cards.map(c => (
                  <div key={c.label} className="admin-stat-card">
                    <div className="admin-stat-icon" style={{ background: `${c.color}22` }}>
                      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke={c.color} strokeWidth="2">
                        <circle cx="12" cy="12" r="10" />
                      </svg>
                    </div>
                    <div>
                      <div className="stat-value" style={{ color: c.color }}>{c.value}</div>
                      <div className="stat-label">{c.label}</div>
                    </div>
                  </div>
                ))}
              </div>
              <div className="card">
                <h3>Quick Navigation</h3>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4,1fr)', gap: 12 }}>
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
