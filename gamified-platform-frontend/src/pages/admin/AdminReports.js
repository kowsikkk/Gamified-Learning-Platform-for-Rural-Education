import { useEffect, useState } from 'react';
import adminService from '../../services/adminService';
import { AdminSidebar } from './AdminDashboard';
import './Admin.css';

const AdminReports = () => {
  const [tab, setTab] = useState('village');
  const [villageData, setVillageData] = useState([]);
  const [courseData, setCourseData] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      adminService.getVillageReport(),
      adminService.getCourseReport(),
    ]).then(([v, c]) => {
      setVillageData(v.data.data);
      setCourseData(c.data.data);
    }).finally(() => setLoading(false));
  }, []);

  const maxStudents = Math.max(...villageData.map(v => v.studentCount), 1);

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Reports</h1>
        <p>Village-wise learning progress and course analytics</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          <div style={{ display: 'flex', gap: 10, marginBottom: 18 }}>
            <button className={`btn ${tab === 'village' ? 'btn-primary' : 'btn-outline'}`} onClick={() => setTab('village')}>
              Village Report
            </button>
            <button className={`btn ${tab === 'course' ? 'btn-primary' : 'btn-outline'}`} onClick={() => setTab('course')}>
              Course Report
            </button>
          </div>

          {loading ? <div className="loading" /> : (
            <>
              {tab === 'village' && (
                <div className="card">
                  <h3>Village-wise Learning Progress</h3>
                  {villageData.length === 0 ? (
                    <p style={{ color: 'var(--text-muted)' }}>No village data available. Students need a village set in their profile.</p>
                  ) : (
                    <div style={{ overflowX: 'auto' }}>
                    <table>
                      <thead>
                        <tr><th>Village</th><th>Students</th><th>Avg XP</th><th>Avg Score</th><th>Distribution</th></tr>
                      </thead>
                      <tbody>
                        {villageData.map(v => (
                          <tr key={v.village}>
                            <td style={{ fontWeight: 600 }}>{v.village}</td>
                            <td>{v.studentCount}</td>
                            <td style={{ color: 'var(--amber)', fontWeight: 600 }}>{v.averageXp}</td>
                            <td style={{ color: 'var(--green)', fontWeight: 600 }}>{v.averageScore}%</td>
                            <td style={{ minWidth: 160 }}>
                              <div className="village-bar-wrap">
                                <div className="village-bar-bg">
                                  <div className="village-bar-fill"
                                    style={{ width: `${(v.studentCount / maxStudents) * 100}%` }} />
                                </div>
                                <span className="village-bar-label">{v.studentCount}</span>
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                    </div>
                  )}
                </div>
              )}

              {tab === 'course' && (
                <div className="card">
                  <h3>Course Performance Report</h3>
                  <div style={{ overflowX: 'auto' }}>
                    <table>
                      <thead>
                        <tr><th>ID</th><th>Course</th><th>Teacher</th><th>Difficulty</th><th>Lessons</th></tr>
                      </thead>
                      <tbody>
                        {courseData.map(c => (
                          <tr key={c.courseId}>
                            <td>{c.courseId}</td>
                            <td style={{ fontWeight: 600 }}>{c.title}</td>
                            <td>{c.teacher}</td>
                            <td>
                              <span style={{
                                color: c.difficulty === 'EASY' ? 'var(--green)' : c.difficulty === 'HARD' ? 'var(--rose)' : 'var(--amber)',
                                fontWeight: 600, fontSize: '0.82rem'
                              }}>{c.difficulty}</span>
                            </td>
                            <td>{c.lessonCount}</td>
                          </tr>
                        ))}
                        {courseData.length === 0 && (
                          <tr><td colSpan={5} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No courses yet</td></tr>
                        )}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
};

export default AdminReports;
