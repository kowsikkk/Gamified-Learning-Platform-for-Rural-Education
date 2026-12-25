import { useEffect, useState } from 'react';
import adminService from '../../services/adminService';
import { AdminSidebar } from './AdminDashboard';
import './Admin.css';

const AdminCourses = () => {
  const [courses, setCourses] = useState([]);
  const [filtered, setFiltered] = useState([]);
  const [search, setSearch] = useState('');

  useEffect(() => { load(); }, []);

  const load = () => adminService.getCourses().then(r => {
    setCourses(r.data.data);
    setFiltered(r.data.data);
  });

  const handleSearch = (v) => {
    setSearch(v);
    const q = v.toLowerCase();
    setFiltered(courses.filter(c =>
      c.title?.toLowerCase().includes(q) ||
      c.teacher?.name?.toLowerCase().includes(q)
    ));
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this course and all its lessons/quizzes?')) return;
    await adminService.deleteCourse(id);
    load();
  };

  const diffColor = { EASY: 'var(--green)', MEDIUM: 'var(--amber)', HARD: 'var(--rose)' };

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Course Management</h1>
        <p>Monitor all courses on the platform</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          <div className="card">
            <div className="section-header">
              <h2>All Courses ({filtered.length})</h2>
            </div>
            <div className="search-bar">
              <input placeholder="Search by title or teacher..."
                value={search} onChange={e => handleSearch(e.target.value)} />
            </div>
            <div style={{ overflowX: 'auto' }}>
              <table>
                <thead>
                  <tr><th>ID</th><th>Title</th><th>Description</th><th>Difficulty</th><th>Created By</th><th>Lessons</th><th>Actions</th></tr>
                </thead>
                <tbody>
                  {filtered.map(c => (
                    <tr key={c.courseId}>
                      <td>{c.courseId}</td>
                      <td style={{ fontWeight: 600 }}>{c.title}</td>
                      <td style={{ color: 'var(--text-secondary)', maxWidth: 200 }}>{c.description}</td>
                      <td>
                        <span style={{ color: diffColor[(c.difficulty || '').toUpperCase()] || 'var(--text-muted)', fontWeight: 600, fontSize: '0.82rem' }}>
                          {(c.difficulty || 'EASY').toUpperCase()}
                        </span>
                      </td>
                      <td>{c.teacher?.name || '—'}</td>
                      <td>{c.lessons?.length ?? 0}</td>
                      <td>
                        <button className="btn-del" onClick={() => handleDelete(c.courseId)}>Delete</button>
                      </td>
                    </tr>
                  ))}
                  {filtered.length === 0 && (
                    <tr><td colSpan={7} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No courses found</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default AdminCourses;
