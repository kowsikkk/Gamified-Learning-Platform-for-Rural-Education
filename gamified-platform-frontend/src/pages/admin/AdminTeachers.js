import { useEffect, useState } from 'react';
import adminService from '../../services/adminService';
import { AdminSidebar } from './AdminDashboard';
import './Admin.css';

const EMPTY = { name: '', email: '', password: '', subject: '' };

const AdminTeachers = () => {
  const [teachers, setTeachers] = useState([]);
  const [filtered, setFiltered] = useState([]);
  const [search, setSearch] = useState('');
  const [modal, setModal] = useState(null); // null | 'add' | { mode:'edit', teacher }
  const [form, setForm] = useState(EMPTY);
  const [msg, setMsg] = useState('');

  useEffect(() => { load(); }, []);

  const load = () => adminService.getTeachers().then(r => {
    setTeachers(r.data.data);
    setFiltered(r.data.data);
  });

  const handleSearch = (v) => {
    setSearch(v);
    const q = v.toLowerCase();
    setFiltered(teachers.filter(t =>
      t.name?.toLowerCase().includes(q) || t.subject?.toLowerCase().includes(q)
    ));
  };

  const openAdd = () => { setForm(EMPTY); setMsg(''); setModal('add'); };
  const openEdit = (t) => {
    setForm({ name: t.name, email: t.email, password: '', subject: t.subject });
    setMsg('');
    setModal({ mode: 'edit', teacher: t });
  };

  const handleSubmit = async () => {
    try {
      if (modal === 'add') {
        await adminService.createTeacher(form);
        setMsg('Teacher added');
      } else {
        await adminService.updateTeacher(modal.teacher.teacherId, form);
        setMsg('Teacher updated');
      }
      load();
      setTimeout(() => setModal(null), 800);
    } catch (e) {
      setMsg(e.response?.data?.message || 'Operation failed');
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this teacher?')) return;
    await adminService.deleteTeacher(id);
    load();
  };

  const isAdd = modal === 'add';

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Teacher Management</h1>
        <p>Add, approve and manage teachers</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          <div className="card">
            <div className="section-header">
              <h2>All Teachers ({filtered.length})</h2>
              <button className="btn btn-primary" onClick={openAdd}>Add Teacher</button>
            </div>
            <div className="search-bar">
              <input placeholder="Search by name or subject..."
                value={search} onChange={e => handleSearch(e.target.value)} />
            </div>
            <div style={{ overflowX: 'auto' }}>
              <table>
                <thead>
                  <tr><th>ID</th><th>Name</th><th>Email</th><th>Subject</th><th>Actions</th></tr>
                </thead>
                <tbody>
                  {filtered.map(t => (
                    <tr key={t.teacherId}>
                      <td>{t.teacherId}</td>
                      <td>{t.name}</td>
                      <td>{t.email}</td>
                      <td><span className="badge-chip" style={{ background: 'var(--teal-dim)', color: 'var(--teal)' }}>{t.subject}</span></td>
                      <td>
                        <div className="action-btns">
                          <button className="btn-edit" onClick={() => openEdit(t)}>Edit</button>
                          <button className="btn-del" onClick={() => handleDelete(t.teacherId)}>Remove</button>
                        </div>
                      </td>
                    </tr>
                  ))}
                  {filtered.length === 0 && (
                    <tr><td colSpan={5} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No teachers found</td></tr>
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
            <h3>{isAdd ? 'Add Teacher' : 'Edit Teacher'}</h3>
            {msg && <div className={`alert ${msg.includes('added') || msg.includes('updated') ? 'alert-success' : 'alert-error'}`}>{msg}</div>}
            <div className="form-group">
              <label>Name</label>
              <input value={form.name} onChange={e => setForm({ ...form, name: e.target.value })} />
            </div>
            <div className="form-group">
              <label>Email</label>
              <input type="email" value={form.email} disabled={!isAdd}
                onChange={e => setForm({ ...form, email: e.target.value })} />
            </div>
            <div className="form-group">
              <label>{isAdd ? 'Password' : 'New Password (leave blank to keep)'}</label>
              <input type="password" value={form.password}
                onChange={e => setForm({ ...form, password: e.target.value })} />
            </div>
            <div className="form-group">
              <label>Subject</label>
              <input value={form.subject} onChange={e => setForm({ ...form, subject: e.target.value })} />
            </div>
            <div className="modal-footer">
              <button className="btn btn-outline" onClick={() => setModal(null)}>Cancel</button>
              <button className="btn btn-primary" onClick={handleSubmit}>
                {isAdd ? 'Add Teacher' : 'Save Changes'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default AdminTeachers;
