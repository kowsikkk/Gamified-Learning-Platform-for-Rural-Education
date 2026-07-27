import { useEffect, useState } from 'react';
import adminService from '../../services/adminService';
import { AdminSidebar } from './AdminDashboard';
import './Admin.css';

const AdminParents = () => {
  const [parents, setParents] = useState([]);
  const [filtered, setFiltered] = useState([]);
  const [search, setSearch] = useState('');

  useEffect(() => {
    adminService.getParents().then(r => {
      setParents(r.data.data);
      setFiltered(r.data.data);
    });
  }, []);

  const handleSearch = (v) => {
    setSearch(v);
    const q = v.toLowerCase();
    setFiltered(parents.filter(p =>
      p.name?.toLowerCase().includes(q) || p.email?.toLowerCase().includes(q)
    ));
  };

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Parent Management</h1>
        <p>View parent details and linked students</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          <div className="card">
            <div className="section-header">
              <h2>All Parents ({filtered.length})</h2>
            </div>
            <div className="search-bar">
              <input placeholder="Search by name or email..."
                value={search} onChange={e => handleSearch(e.target.value)} />
            </div>
            <div style={{ overflowX: 'auto' }}>
              <table>
                <thead>
                  <tr><th>ID</th><th>Name</th><th>Email</th><th>Mobile</th><th>Relationship</th></tr>
                </thead>
                <tbody>
                  {filtered.map(p => (
                    <tr key={p.parentId}>
                      <td>{p.parentId}</td>
                      <td>{p.name}</td>
                      <td>{p.email}</td>
                      <td>{p.mobile || '—'}</td>
                      <td>{p.relationship || '—'}</td>
                    </tr>
                  ))}
                  {filtered.length === 0 && (
                    <tr><td colSpan={5} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No parents found</td></tr>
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

export default AdminParents;
