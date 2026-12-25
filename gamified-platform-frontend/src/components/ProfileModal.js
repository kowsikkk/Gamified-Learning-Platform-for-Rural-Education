import { useState, useEffect, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import { getLevel, getLevelProgress } from '../utils/helpers';
import { useTranslation } from '../utils/i18n';
import AvatarDisplay from './AvatarDisplay';
import './ProfileModal.css';

/* ── SVG donut chart ── */
const DonutChart = ({ value, max, color, label, size = 90 }) => {
  const pct = max > 0 ? Math.min(value / max, 1) : 0;
  const r = 34, cx = 45, cy = 45;
  const circ = 2 * Math.PI * r;
  const dash = pct * circ;
  return (
    <div className="donut-wrap">
      <svg width={size} height={size} viewBox="0 0 90 90">
        <circle cx={cx} cy={cy} r={r} fill="none" stroke="var(--border)" strokeWidth="8" />
        <circle cx={cx} cy={cy} r={r} fill="none" stroke={color} strokeWidth="8"
          strokeDasharray={`${dash} ${circ}`} strokeLinecap="round"
          transform="rotate(-90 45 45)" style={{ transition: 'stroke-dasharray 0.6s ease' }} />
        <text x={cx} y={cy + 5} textAnchor="middle" fontSize="13" fontWeight="700" fill={color}>
          {Math.round(pct * 100)}%
        </text>
      </svg>
      <div className="donut-label">{label}</div>
    </div>
  );
};

/* ── bar chart ── */
const BarChart = ({ data }) => {
  const max = Math.max(...data.map(d => d.value), 1);
  return (
    <div className="bar-chart">
      {data.map((d, i) => (
        <div key={i} className="bar-item">
          <div className="bar-track">
            <div className="bar-fill" style={{ height: `${(d.value / max) * 100}%`, background: d.color }} />
          </div>
          <div className="bar-val">{d.value}</div>
          <div className="bar-name">{d.name}</div>
        </div>
      ))}
    </div>
  );
};

const ProfileModal = ({ onClose }) => {
  const { user, updateUser } = useAuth();
  const { t } = useTranslation();
  const [tab, setTab] = useState('profile');
  const [profile, setProfile] = useState(null);
  const [progress, setProgress] = useState([]);
  const [badges, setBadges] = useState([]);
  const [editForm, setEditForm] = useState({});
  const [pwForm, setPwForm] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [msg, setMsg] = useState({ text: '', type: '' });
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const overlayRef = useRef();

  const role = user?.role;

  useEffect(() => {
    const fetchAll = async () => {
      try {
        if (role === 'ADMIN') {
          setProfile({
            name: user?.name || 'Administrator',
            email: user?.email || '',
            role: 'ADMIN'
          });
          setLoading(false);
          return;
        }
        let profileRes;
        if (role === 'STUDENT') {
          const [p, pr, b] = await Promise.all([
            api.get('/student/profile'),
            api.get('/student/progress'),
            api.get('/student/badges'),
          ]);
          profileRes = p.data.data;
          setProgress(pr.data.data || []);
          setBadges(b.data.data || []);
          if (profileRes) {
            updateUser(profileRes);
          }
        } else if (role === 'TEACHER') {
          profileRes = (await api.get('/teacher/profile')).data.data;
        } else if (role === 'PARENT') {
          profileRes = (await api.get('/parent/profile')).data.data;
        }
        setProfile(profileRes);
        setEditForm(profileRes || {});
      } catch {
        setMsg({ text: 'Failed to load profile', type: 'error' });
      } finally {
        setLoading(false);
      }
    };
    fetchAll();
  }, [role, updateUser, user?.email, user?.name]);

  const notify = (text, type = 'success') => {
    setMsg({ text, type });
    setTimeout(() => setMsg({ text: '', type: '' }), 3000);
  };

  const handleSaveProfile = async () => {
    setSaving(true);
    try {
      const ep = role === 'STUDENT' ? '/student/profile'
        : role === 'TEACHER' ? '/teacher/profile' : '/parent/profile';
      const res = await api.put(ep, editForm);
      setProfile(res.data.data);
      updateUser(res.data.data);
      window.dispatchEvent(new CustomEvent('profilechanged', { detail: res.data.data }));
      notify(t('saveChanges') + ' ✓');
      setTab('profile');
    } catch (e) {
      notify(e.response?.data?.message || 'Update failed', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleChangePassword = async () => {
    if (pwForm.newPassword !== pwForm.confirm) { notify('Passwords do not match', 'error'); return; }
    if (pwForm.newPassword.length < 4) { notify('Minimum 4 characters required', 'error'); return; }
    setSaving(true);
    try {
      const ep = role === 'STUDENT' ? '/student/change-password'
        : role === 'TEACHER' ? '/teacher/change-password' : '/parent/change-password';
      await api.put(ep, { currentPassword: pwForm.currentPassword, newPassword: pwForm.newPassword });
      notify('Password changed successfully');
      setPwForm({ currentPassword: '', newPassword: '', confirm: '' });
      setTab('profile');
    } catch (e) {
      notify(e.response?.data?.message || 'Password change failed', 'error');
    } finally {
      setSaving(false);
    }
  };

  const completed = progress.filter(p => p.status === 'COMPLETED').length;
  const avgScore  = progress.length ? Math.round(progress.reduce((a, p) => a + (p.score || 0), 0) / progress.length) : 0;
  const level     = profile ? getLevel(profile.xp || 0) : 1;
  const lvlPct    = profile ? getLevelProgress(profile.xp || 0) : 0;

  const roleColor = { STUDENT: 'var(--accent)', TEACHER: 'var(--green)', PARENT: 'var(--purple)' };
  const color = roleColor[role] || 'var(--accent)';

  const tabs = ['profile', ...(role !== 'ADMIN' ? ['edit', 'password'] : []), ...(role === 'STUDENT' ? ['stats'] : [])];
  const tabLabel = { profile: t('profile'), edit: t('edit'), password: t('password'), stats: t('stats') };

  const barData = [
    { name: 'Done',   value: completed,       color: 'var(--green)'  },
    { name: 'Total',  value: progress.length, color: 'var(--accent)' },
    { name: 'Badges', value: badges.length,   color: 'var(--amber)'  },
    { name: 'Level',  value: level,           color: 'var(--purple)' },
  ];

  return (
    <div className="pm-overlay" ref={overlayRef} onClick={e => e.target === overlayRef.current && onClose()}>
      <div className="pm-modal">

        {/* header with equipped avatar & frame */}
        <div className="pm-header" style={{ borderBottom: `2px solid ${color}` }}>
          {role === 'STUDENT' ? (
            <AvatarDisplay avatar={profile?.avatar || user?.avatar || 'boy'} frame={profile?.profileFrame || user?.profileFrame || 'none'} size={48} />
          ) : (
            <div className="pm-avatar" style={{ background: `${color}18`, border: `2px solid ${color}` }}>
              <span style={{ fontSize: '1.6rem' }}>👤</span>
            </div>
          )}
          <div className="pm-header-info">
            <div className="pm-name">{profile?.name || user?.name || '—'}</div>
            <div className="pm-role" style={{ color }}>{role}</div>
            <div className="pm-email">{profile?.email || '—'}</div>
          </div>
          <button className="pm-close" onClick={onClose}>
            <svg viewBox="0 0 14 14" width="12" height="12" fill="none">
              <path d="M1 1l12 12M13 1L1 13" stroke="currentColor" strokeWidth="2" strokeLinecap="round"/>
            </svg>
          </button>
        </div>

        {/* tabs */}
        <div className="pm-tabs">
          {tabs.map(item => (
            <button key={item} className={`pm-tab ${tab === item ? 'active' : ''}`}
              onClick={() => { setTab(item); setMsg({ text: '', type: '' }); }}
              style={tab === item ? { borderBottomColor: color, color } : {}}>
              {tabLabel[item]}
            </button>
          ))}
        </div>

        {msg.text && (
          <div className={`pm-msg ${msg.type === 'error' ? 'pm-msg-error' : 'pm-msg-success'}`}>
            {msg.text}
          </div>
        )}

        <div className="pm-body">
          {loading ? (
            <div className="loading" style={{ padding: 40 }}>{t('loading')}</div>
          ) : (

            /* PROFILE TAB */
            tab === 'profile' ? (
              <div className="pm-profile-view">
                {role === 'ADMIN' && (
                  <div className="pm-info-grid">
                    <InfoRow label={t('profile')}  value={profile?.name || user?.name || 'Administrator'} />
                    <InfoRow label="Email" value={profile?.email || user?.email || '—'} />
                    <InfoRow label="Role"  value="Platform Admin" color="var(--purple)" />
                  </div>
                )}
                {role === 'STUDENT' && (
                  <>
                    <div className="pm-info-grid">
                      <InfoRow label={t('school')}  value={profile?.school} />
                      <InfoRow label={t('class')}   value={profile?.studentClass} />
                      <InfoRow label={t('village')} value={profile?.village || '—'} />
                      <InfoRow label="XP"      value={profile?.xp}          color="var(--accent)" />
                      <InfoRow label={t('currentLevel')}   value={`Level ${level}`}      color="var(--amber)"  />
                      <InfoRow label={t('coins')}   value={profile?.coins}        color="var(--amber)"  />
                    </div>
                    {profile?.parent && (
                      <div className="pm-section">
                        <div className="pm-section-title">Parent Info</div>
                        <InfoRow label="Name"         value={profile.parent.name} />
                        <InfoRow label="Email"        value={profile.parent.email} />
                        <InfoRow label="Mobile"       value={profile.parent.mobile} />
                        <InfoRow label="Relationship" value={profile.parent.relationship} />
                      </div>
                    )}
                    <div className="pm-section">
                      <div className="pm-section-title">{t('myBadges')}</div>
                      <div className="pm-badges-row">
                        {badges.length === 0
                          ? <span style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>{t('noBadgesYet')}</span>
                          : badges.map(b => <span key={b.id} className="badge-chip">🏆 {b.badge?.badgeName}</span>)
                        }
                      </div>
                    </div>
                  </>
                )}
                {role === 'TEACHER' && (
                  <div className="pm-info-grid">
                    <InfoRow label="Name"    value={profile?.name} />
                    <InfoRow label="Email"   value={profile?.email} />
                    <InfoRow label="Subject" value={profile?.subject} color="var(--green)" />
                    <InfoRow label="Role"    value="Teacher"          color="var(--green)" />
                  </div>
                )}
                {role === 'PARENT' && (
                  <div className="pm-info-grid">
                    <InfoRow label="Name"         value={profile?.name} />
                    <InfoRow label="Email"        value={profile?.email} />
                    <InfoRow label="Mobile"       value={profile?.mobile} />
                    <InfoRow label="Relationship" value={profile?.relationship} />
                  </div>
                )}
              </div>
            )

            /* EDIT TAB */
            : tab === 'edit' ? (
              <div className="pm-form">
                <div className="form-group">
                  <label>Full Name</label>
                  <input value={editForm.name || ''}
                    onChange={e => setEditForm({ ...editForm, name: e.target.value })} />
                </div>
                {role === 'STUDENT' && (
                  <>
                    <div className="form-group">
                      <label>{t('school')}</label>
                      <input value={editForm.school || ''}
                        onChange={e => setEditForm({ ...editForm, school: e.target.value })} />
                    </div>
                    <div className="form-group">
                      <label>{t('class')}</label>
                      <input value={editForm.studentClass || ''}
                        onChange={e => setEditForm({ ...editForm, studentClass: e.target.value })} />
                    </div>
                    <div className="form-group">
                      <label>{t('village')}</label>
                      <input value={editForm.village || ''}
                        onChange={e => setEditForm({ ...editForm, village: e.target.value })} />
                    </div>
                  </>
                )}
                {role === 'TEACHER' && (
                  <div className="form-group">
                    <label>Subject</label>
                    <input value={editForm.subject || ''}
                      onChange={e => setEditForm({ ...editForm, subject: e.target.value })} />
                  </div>
                )}
                {role === 'PARENT' && (
                  <div className="form-group">
                    <label>Mobile</label>
                    <input value={editForm.mobile || ''}
                      onChange={e => setEditForm({ ...editForm, mobile: e.target.value })} />
                  </div>
                )}
                <button className="btn btn-primary" style={{ width: '100%', marginTop: 8 }}
                  onClick={handleSaveProfile} disabled={saving}>
                  {saving ? t('loading') : t('saveChanges')}
                </button>
              </div>
            )

            /* PASSWORD TAB */
            : tab === 'password' ? (
              <div className="pm-form">
                <div className="form-group">
                  <label>Current Password</label>
                  <input type="password" placeholder="Enter current password"
                    value={pwForm.currentPassword}
                    onChange={e => setPwForm({ ...pwForm, currentPassword: e.target.value })} />
                </div>
                <div className="form-group">
                  <label>New Password</label>
                  <input type="password" placeholder="Enter new password"
                    value={pwForm.newPassword}
                    onChange={e => setPwForm({ ...pwForm, newPassword: e.target.value })} />
                </div>
                <div className="form-group">
                  <label>Confirm New Password</label>
                  <input type="password" placeholder="Confirm new password"
                    value={pwForm.confirm}
                    onChange={e => setPwForm({ ...pwForm, confirm: e.target.value })} />
                </div>
                <button className="btn btn-primary" style={{ width: '100%', marginTop: 8 }}
                  onClick={handleChangePassword} disabled={saving}>
                  {saving ? t('loading') : 'Change Password'}
                </button>
              </div>
            )

            /* STATS TAB — student only */
            : tab === 'stats' ? (
              <div className="pm-stats">
                <div className="pm-donuts">
                  <DonutChart value={completed} max={Math.max(progress.length, 1)} color="var(--green)"  label="Completion" />
                  <DonutChart value={avgScore}  max={100}                           color="var(--accent)" label="Avg Score"  />
                  <DonutChart value={lvlPct}    max={100}                           color="var(--amber)"  label="Level XP"   />
                  <DonutChart value={badges.length} max={5}                         color="var(--purple)" label="Badges"     />
                </div>

                <div className="pm-section-title" style={{ marginTop: 20 }}>Activity Overview</div>
                <BarChart data={barData} />

                <div className="pm-section-title" style={{ marginTop: 20 }}>XP Progress</div>
                <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.85rem', color: 'var(--text-secondary)', marginBottom: 6 }}>
                  <span>Level {level} to Level {level + 1}</span>
                  <span style={{ color: 'var(--accent)' }}>{profile?.xp} XP</span>
                </div>
                <div className="progress-bar-wrap">
                  <div className="progress-bar-fill" style={{ width: `${lvlPct}%` }} />
                </div>

                {progress.length > 0 && (
                  <>
                    <div className="pm-section-title" style={{ marginTop: 20 }}>Recent Lessons</div>
                    {progress.slice(0, 5).map(p => (
                      <div key={p.progressId} className="pm-progress-row">
                        <span className="pm-progress-name">{p.lesson?.title || 'Lesson'}</span>
                        <span className={`pm-status ${p.status === 'COMPLETED' ? 'done' : 'pending'}`}>
                          {p.status}
                        </span>
                        <span className="pm-score">Score: {p.score || 0}</span>
                      </div>
                    ))}
                  </>
                )}
              </div>
            ) : null
          )}
        </div>
      </div>
    </div>
  );
};

const InfoRow = ({ label, value, color }) => (
  <div className="pm-info-row">
    <span className="pm-info-label">{label}</span>
    <span className="pm-info-value" style={color ? { color } : {}}>{value ?? '—'}</span>
  </div>
);

export default ProfileModal;
