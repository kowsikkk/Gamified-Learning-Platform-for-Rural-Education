import { useState } from 'react';
import { useNavigate, Link, useLocation } from 'react-router-dom';
import { login as loginApi } from '../services/authService';
import { useAuth } from '../context/AuthContext';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import { useTranslation } from '../utils/i18n';
import { getFriendlyErrorMessage } from '../utils/errorMessages';
import './Auth.css';

const Login = () => {
  const { t } = useTranslation();
  const { isReady, isBackendBusy, isOnline } = useBackendReadiness();
  const location = useLocation();
  const expired = new URLSearchParams(location.search).get('expired') === '1';

  const [form, setForm] = useState({ email: '', password: '', role: 'STUDENT' });
  const [error, setError] = useState(expired ? 'Session expired. Please log in again.' : '');
  const [loading, setLoading] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (loading || !isOnline || isBackendBusy) return;
    setError('');
    setLoading(true);
    try {
      const normalizedEmail = form.email.trim().toLowerCase();
      const res = await loginApi(normalizedEmail, form.password, form.role);
      const { token, role, name, email } = res.data.data;
      login(token, role, name || normalizedEmail.split('@')[0], { email: email || normalizedEmail });
      const routes = {
        STUDENT: '/student/dashboard',
        TEACHER: '/teacher/dashboard',
        PARENT: '/parent/dashboard',
        ADMIN: '/admin/dashboard'
      };
      navigate(routes[role] || '/login');
    } catch (err) {
      setError(getFriendlyErrorMessage(err, 'Login failed. Please check your credentials and try again.', { isLoginRequest: true }));
    } finally {
      setLoading(false);
    }
  };

  const submitDisabled = loading || !isOnline || isBackendBusy;

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-header">
          <div className="auth-logo">🎮</div>
          <h1>EduQuest</h1>
          <p>{t('appTitle')}</p>
        </div>
        <form onSubmit={handleSubmit}>
          {error && <div className="alert alert-error" role="alert">{error}</div>}
          <div className="form-group">
            <label htmlFor="login-role">Role</label>
            <select id="login-role" value={form.role} onChange={e => setForm({ ...form, role: e.target.value })}>
              <option value="STUDENT">Student</option>
              <option value="TEACHER">Teacher</option>
              <option value="PARENT">Parent</option>
              <option value="ADMIN">Admin</option>
            </select>
          </div>
          <div className="form-group">
            <label htmlFor="login-email">Email</label>
            <input id="login-email" type="email" placeholder="Enter email" value={form.email}
              onChange={e => setForm({ ...form, email: e.target.value })} required autoComplete="email" />
          </div>
          <div className="form-group">
            <label htmlFor="login-password">Password</label>
            <input id="login-password" type="password" placeholder="Enter password" value={form.password}
              onChange={e => setForm({ ...form, password: e.target.value })} required autoComplete="current-password" />
          </div>
          <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={submitDisabled}>
            {loading ? t('loading') : isBackendBusy ? t('backendStartingTitle') : !isOnline ? t('offlineMode') : 'Login'}
          </button>
          {isBackendBusy && (
            <p className="auth-helper-note">{t('serverWakingDisabledHint')}</p>
          )}
          {!isReady && !isBackendBusy && isOnline && (
            <p className="auth-helper-note">{t('loading')}</p>
          )}
        </form>
        <p className="auth-footer">
          New student? <Link to="/register">Register here</Link>
        </p>
        <p className="auth-footer" style={{ marginTop: 8 }}>
          <Link to="/verify-certificate">Verify Certificate</Link>
        </p>
      </div>
    </div>
  );
};

export default Login;
