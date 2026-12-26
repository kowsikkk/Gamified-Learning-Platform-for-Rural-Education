import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import api from '../services/api';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import { useTranslation } from '../utils/i18n';
import { getFriendlyErrorMessage } from '../utils/errorMessages';
import './Auth.css';

const ActivateParent = () => {
  const { t } = useTranslation();
  const { isOnline, isBackendBusy } = useBackendReadiness();
  const [params] = useSearchParams();
  const mode = params.get('mode') === 'link' ? 'link' : 'activate';
  const initialToken = params.get('token') || '';

  const [token, setToken] = useState(initialToken);
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [loading, setLoading] = useState(false);
  const [status, setStatus] = useState({ type: '', message: '' });

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (loading || !isOnline || isBackendBusy) return;
    setStatus({ type: '', message: '' });
    if (!token.trim()) {
      setStatus({ type: 'error', message: 'Verification token is required.' });
      return;
    }

    if (mode === 'activate') {
      if (password.length < 8) {
        setStatus({ type: 'error', message: 'Password must be at least 8 characters long.' });
        return;
      }
      if (password !== confirm) {
        setStatus({ type: 'error', message: 'Passwords do not match.' });
        return;
      }
    }

    setLoading(true);
    try {
      if (mode === 'link') {
        const res = await api.post(`/api/public/parent/confirm-link?token=${encodeURIComponent(token.trim())}`);
        setStatus({ type: 'success', message: res.data?.data?.message || 'Child linked successfully!' });
      } else {
        const res = await api.post('/api/public/parent/activate', { token: token.trim(), password });
        setStatus({ type: 'success', message: res.data?.data?.message || 'Parent account activated! You can now log in.' });
      }
    } catch (err) {
      setStatus({ type: 'error', message: getFriendlyErrorMessage(err, 'Verification failed. The token may be invalid or expired.') });
    } finally {
      setLoading(false);
    }
  };

  const submitDisabled = loading || !isOnline || isBackendBusy;

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-header">
          <div className="auth-logo">🔐</div>
          <h1>{mode === 'link' ? 'Verify Child Link' : 'Activate Parent Account'}</h1>
          <p>{mode === 'link' ? 'Confirm linking an additional student to your account.' : 'Set a secure password to activate your EduQuest parent account.'}</p>
        </div>

        <form onSubmit={handleSubmit}>
          {status.message && (
            <div className={`alert ${status.type === 'success' ? 'alert-success' : 'alert-error'}`} role="alert">
              {status.message}
            </div>
          )}

          <div className="form-group">
            <label htmlFor="act-token">One-Time Token</label>
            <input id="act-token" type="text" value={token} onChange={e => setToken(e.target.value)} required placeholder="Paste verification token" />
          </div>

          {mode === 'activate' && (
            <>
              <div className="form-group">
                <label htmlFor="act-pw">New Password (min 8 chars)</label>
                <input id="act-pw" type="password" value={password} onChange={e => setPassword(e.target.value)} required minLength={8} autoComplete="new-password" />
              </div>
              <div className="form-group">
                <label htmlFor="act-pw2">Confirm Password</label>
                <input id="act-pw2" type="password" value={confirm} onChange={e => setConfirm(e.target.value)} required minLength={8} autoComplete="new-password" />
              </div>
            </>
          )}

          <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={submitDisabled}>
            {loading ? 'Processing...' : isBackendBusy ? t('backendStartingTitle') : !isOnline ? t('offlineMode') : mode === 'link' ? 'Confirm Child Link' : 'Activate Account'}
          </button>
          {isBackendBusy && (
            <p className="auth-helper-note">{t('serverWakingDisabledHint')}</p>
          )}
        </form>

        <p className="auth-footer">
          <Link to="/login">Return to Login</Link>
        </p>
      </div>
    </div>
  );
};

export default ActivateParent;
