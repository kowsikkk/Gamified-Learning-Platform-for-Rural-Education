import { useEffect, useState } from 'react';
import adminService from '../../services/adminService';
import { AdminSidebar } from './AdminDashboard';
import './Admin.css';

const EMPTY = { name: '', studentClass: '', school: '', village: '', xp: '' };

const AdminStudents = () => {
  const [students, setStudents] = useState([]);
  const [filtered, setFiltered] = useState([]);
  const [search, setSearch] = useState('');
  const [modal, setModal] = useState(null); // null | { mode:'view'|'edit', student }
  const [form, setForm] = useState(EMPTY);
  const [msg, setMsg] = useState('');

  useEffect(() => {
    load();
  }, []);

  const load = () => adminService.getStudents().then(r => {
    setStudents(r.data.data);
    setFiltered(r.data.data);
  });

  const handleSearch = (v) => {
    setSearch(v);
    const q = v.toLowerCase();
    setFiltered(students.filter(s =>
      s.name?.toLowerCase().includes(q) ||
      s.school?.toLowerCase().includes(q) ||
      s.village?.toLowerCase().includes(q)
    ));
  };

  const openEdit = (s) => {
    setForm({ name: s.name || '', studentClass: s.studentClass || '', school: s.school || '', village: s.village || '', xp: s.xp ?? '' });
    setModal({ mode: 'edit', student: s });
    setMsg('');
  };

  const openView = (s) => setModal({ mode: 'view', student: s });

  const handleSave = async () => {
    try {
      await adminService.updateStudent(modal.student.studentId, form);
      setMsg('Updated successfully');
      load();
      setTimeout(() => setModal(null), 800);
    } catch { setMsg('Update failed'); }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this student?')) return;
    await adminService.deleteStudent(id);
    load();
  };

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Student Management</h1>
        <p>View, edit and remove students</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          <div className="card">
            <div className="section-header">
              <h2>All Students ({filtered.length})</h2>
            </div>
            <div className="search-bar">
              <input placeholder="Search by name, school, village..."
                value={search} onChange={e => handleSearch(e.target.value)} />
            </div>
            <div style={{ overflowX: 'auto' }}>
              <table>
                <thead>
                  <tr>
                    <th>ID</th><th>Name</th><th>Class</th><th>School</th>
                    <th>Village</th><th>XP</th><th>Parent</th><th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filtered.map(s => (
                    <tr key={s.studentId}>
                      <td>{s.studentId}</td>
                      <td>{s.name}</td>
                      <td>{s.studentClass}</td>
                      <td>{s.school}</td>
                      <td>{s.village}</td>
                      <td style={{ color: 'var(--amber)', fontWeight: 600 }}>{s.xp}</td>
                      <td>{s.parent?.name || '—'}</td>
                      <td>
                        <div className="action-btns">
                          <button className="btn-edit" onClick={() => openView(s)}>View</button>
                          <button className="btn-edit" onClick={() => openEdit(s)}>Edit</button>
                          <button className="btn-del" onClick={() => handleDelete(s.studentId)}>Delete</button>
                        </div>
                      </td>
                    </tr>
                  ))}
                  {filtered.length === 0 && (
                    <tr><td colSpan={8} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No students found</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>

      {modal && (
        <div className="modal-overlay" onClick={() => setModal(null)}>
          <div className="modal-box" onClick={e => e.stopPropagation()}>
            {modal.mode === 'view' ? (
              <>
                <h3>Student Details</h3>
                {[
                  ['Name', modal.student.name],
                  ['Email', modal.student.email],
                  ['Class', modal.student.studentClass],
                  ['School', modal.student.school],
                  ['Village', modal.student.village],
                  ['XP', modal.student.xp],
                  ['Level', modal.student.level],
                  ['Coins', modal.student.coins],
                  ['Parent Name', modal.student.parent?.name],
                  ['Parent Email', modal.student.parent?.email],
                  ['Parent Mobile', modal.student.parent?.mobile],
                ].map(([k, v]) => v != null && (
                  <div key={k} style={{ display: 'flex', gap: 12, marginBottom: 10 }}>
                    <span style={{ color: 'var(--text-muted)', width: 120, flexShrink: 0 }}>{k}</span>
                    <span style={{ color: 'var(--text-primary)', fontWeight: 500 }}>{v}</span>
                  </div>
                ))}
                <div className="modal-footer">
                  <button className="btn btn-outline" onClick={() => setModal(null)}>Close</button>
                </div>
              </>
            ) : (
              <>
                <h3>Edit Student</h3>
                {msg && <div className={`alert ${msg.includes('success') ? 'alert-success' : 'alert-error'}`}>{msg}</div>}
                {['name','studentClass','school','village'].map(f => (
                  <div className="form-group" key={f}>
                    <label>{f.charAt(0).toUpperCase() + f.slice(1)}</label>
                    <input value={form[f]} onChange={e => setForm({ ...form, [f]: e.target.value })} />
                  </div>
                ))}
                <div className="form-group">
                  <label>XP</label>
                  <input type="number" value={form.xp} onChange={e => setForm({ ...form, xp: e.target.value })} />
                </div>
                <div className="modal-footer">
                  <button className="btn btn-outline" onClick={() => setModal(null)}>Cancel</button>
                  <button className="btn btn-primary" onClick={handleSave}>Save Changes</button>
                </div>
              </>
            )}
          </div>
        </div>
      )}
    </div>
  );
};

export default AdminStudents;
