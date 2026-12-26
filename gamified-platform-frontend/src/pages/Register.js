import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { registerStudent } from '../services/authService';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import { useTranslation } from '../utils/i18n';
import { getFriendlyErrorMessage } from '../utils/errorMessages';
import './Auth.css';

const Register = () => {
  const { t } = useTranslation();
  const { isOnline, isBackendBusy } = useBackendReadiness();
  const [form, setForm] = useState({
    name: '', email: '', password: '', school: '', studentClass: '', village: '',
    parentName: '', parentEmail: '', parentMobile: '', parentRelationship: 'Father'
  });
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  const set = (k, v) => setForm(f => ({...f, [k]: v}));

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (loading || !isOnline || isBackendBusy) return;
    setError(''); setSuccess('');
    setLoading(true);
    try {
      await registerStudent(form);
      setSuccess('Registration successful! Parent credentials sent via email. Redirecting...');
      setTimeout(() => navigate('/login'), 2500);
    } catch (err) {
      setError(getFriendlyErrorMessage(err, 'Registration failed. Please check your details and try again.'));
    } finally {
      setLoading(false);
    }
  };

  const submitDisabled = loading || !isOnline || isBackendBusy;

  return (
    <div className="auth-page">
      <div className="auth-card auth-card-wide">
        <div className="auth-header">
          <div className="auth-logo">🎮</div>
          <h1>Student Registration</h1>
          <p>Create your learning account</p>
        </div>
        <form onSubmit={handleSubmit}>
          {error && <div className="alert alert-error">{error}</div>}
          {success && <div className="alert alert-success">{success}</div>}

          <div className="auth-section-title">Student Information</div>
          <div className="grid-2">
            <div className="form-group">
              <label>Full Name</label>
              <input placeholder="Your name" value={form.name} onChange={e=>set('name',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>Email</label>
              <input type="email" placeholder="student@email.com" value={form.email} onChange={e=>set('email',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>Password</label>
              <input type="password" placeholder="Create password" value={form.password} onChange={e=>set('password',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>Class</label>
              <input placeholder="e.g. 8th Grade" value={form.studentClass} onChange={e=>set('studentClass',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>School</label>
              <input placeholder="School name" value={form.school} onChange={e=>set('school',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>Village</label>
              <input placeholder="Village/Town" value={form.village} onChange={e=>set('village',e.target.value)} />
            </div>
          </div>

          <div className="auth-section-title">Parent Information</div>
          <div className="grid-2">
            <div className="form-group">
              <label>Parent Name</label>
              <input placeholder="Parent's name" value={form.parentName} onChange={e=>set('parentName',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>Parent Email</label>
              <input type="email" placeholder="parent@email.com" value={form.parentEmail} onChange={e=>set('parentEmail',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>Parent Mobile</label>
              <input placeholder="Mobile number" value={form.parentMobile} onChange={e=>set('parentMobile',e.target.value)} required />
            </div>
            <div className="form-group">
              <label>Relationship</label>
              <select value={form.parentRelationship} onChange={e=>set('parentRelationship',e.target.value)}>
                <option>Father</option>
                <option>Mother</option>
                <option>Guardian</option>
              </select>
            </div>
          </div>

          <button type="submit" className="btn btn-primary" style={{width:'100%',marginTop:8}} disabled={submitDisabled}>
            {loading ? 'Registering...' : isBackendBusy ? t('backendStartingTitle') : !isOnline ? t('offlineMode') : 'Register'}
          </button>
          {isBackendBusy && (
            <p className="auth-helper-note">{t('serverWakingDisabledHint')}</p>
          )}
        </form>
        <p className="auth-footer">Already have an account? <Link to="/login">Login</Link></p>
      </div>
    </div>
  );
};

export default Register;
