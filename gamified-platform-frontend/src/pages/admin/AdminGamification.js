import { useEffect, useState } from 'react';
import adminService from '../../services/adminService';
import { AdminSidebar } from './AdminDashboard';
import './Admin.css';

const XP_RULES = [
  { event: 'Quiz Completion',   xp: 20 },
  { event: 'Lesson Completion', xp: 50 },
  { event: 'Daily Login',       xp: 10 },
];

const EMPTY_BADGE = { badgeName: '', description: '' };

const AdminGamification = () => {
  const [badges, setBadges] = useState([]);
  const [modal, setModal] = useState(null); // null | 'add' | { mode:'edit', badge }
  const [form, setForm] = useState(EMPTY_BADGE);
  const [msg, setMsg] = useState('');

  useEffect(() => { load(); }, []);

  const load = () => adminService.getBadges().then(r => setBadges(r.data.data)).catch(() => {});

  const openAdd = () => { setForm(EMPTY_BADGE); setMsg(''); setModal('add'); };
  const openEdit = (b) => { setForm({ badgeName: b.badgeName, description: b.description }); setMsg(''); setModal({ mode: 'edit', badge: b }); };

  const handleSubmit = async () => {
    try {
      if (modal === 'add') {
        await adminService.createBadge(form);
        setMsg('Badge created');
      } else {
        await adminService.updateBadge(modal.badge.badgeId, form);
        setMsg('Badge updated');
      }
      load();
      setTimeout(() => setModal(null), 700);
    } catch { setMsg('Operation failed'); }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this badge?')) return;
    await adminService.deleteBadge(id);
    load();
  };

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Gamification Management</h1>
        <p>Manage badges and XP reward rules</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">

          {/* XP Rules */}
          <div className="card" style={{ marginBottom: 24 }}>
            <h3>XP Rules</h3>
            <div style={{ overflowX: 'auto' }}>
            <table>
              <thead>
                <tr><th>Event</th><th>XP Reward</th></tr>
              </thead>
              <tbody>
                {XP_RULES.map(r => (
                  <tr key={r.event}>
                    <td>{r.event}</td>
                    <td>
                      <span style={{ color: 'var(--amber)', fontWeight: 700, fontSize: '1rem' }}>+{r.xp} XP</span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            </div>
          </div>

          {/* Badges */}
          <div className="card">
            <div className="section-header">
              <h3>Badge Catalog ({badges.length})</h3>
              <button className="btn btn-primary" onClick={openAdd}>Add Badge</button>
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(min(100%, 240px), 1fr))', gap: 14 }}>
              {badges.map(b => (
                <div key={b.badgeId} style={{
                  background: 'var(--bg-surface)',
                  border: '1px solid var(--border)',
                  borderRadius: 'var(--radius-md)',
                  padding: '16px 18px',
                }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                    <div>
                      <div style={{ fontWeight: 700, color: 'var(--amber)', marginBottom: 4 }}>{b.badgeName}</div>
                      <div style={{ fontSize: '0.83rem', color: 'var(--text-secondary)' }}>{b.description}</div>
                    </div>
                    <div className="action-btns" style={{ flexDirection: 'column', gap: 6 }}>
                      <button className="btn-edit" onClick={() => openEdit(b)}>Edit</button>
                      <button className="btn-del" onClick={() => handleDelete(b.badgeId)}>Del</button>
                    </div>
                  </div>
                </div>
              ))}
              {badges.length === 0 && (
                <div style={{ color: 'var(--text-muted)', gridColumn: '1/-1', textAlign: 'center', padding: 24 }}>
                  No badges yet. Add one above.
                </div>
              )}
            </div>
          </div>
        </div>
      </div>

      {modal && (
        <div className="modal-overlay" onClick={() => setModal(null)}>
          <div className="modal-box" onClick={e => e.stopPropagation()}>
            <h3>{modal === 'add' ? 'Add Badge' : 'Edit Badge'}</h3>
            {msg && <div className={`alert ${msg.includes('fail') ? 'alert-error' : 'alert-success'}`}>{msg}</div>}
            <div className="form-group">
              <label>Badge Name</label>
              <input value={form.badgeName} onChange={e => setForm({ ...form, badgeName: e.target.value })} placeholder="e.g. Quiz Master" />
            </div>
            <div className="form-group">
              <label>Requirement / Description</label>
              <input value={form.description} onChange={e => setForm({ ...form, description: e.target.value })} placeholder="e.g. Complete 10 quizzes" />
            </div>
            <div className="modal-footer">
              <button className="btn btn-outline" onClick={() => setModal(null)}>Cancel</button>
              <button className="btn btn-primary" onClick={handleSubmit}>
                {modal === 'add' ? 'Create Badge' : 'Save Changes'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default AdminGamification;
