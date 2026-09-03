import { useState, useEffect, useCallback } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import ProfileModal from './ProfileModal';
import NotificationDrawer from './NotificationDrawer';
import SettingsModal from './SettingsModal';
import OfflineStatusBar from './OfflineStatusBar';
import AvatarDisplay from './AvatarDisplay';
import { getUnreadNotificationCount } from '../services/notificationService';
import { useTranslation } from '../utils/i18n';
import { audioEngine } from '../utils/audioEngine';
import './Navbar.css';

const Navbar = () => {
  const { user, logout, refreshProfile } = useAuth();
  const navigate = useNavigate();
  const { t, lang, setLanguage } = useTranslation();
  const [showProfile, setShowProfile] = useState(false);
  const [showNotifs, setShowNotifs] = useState(false);
  const [showSettings, setShowSettings] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);

  const fetchUnread = useCallback(async () => {
    if (!user) return;
    try {
      const res = await getUnreadNotificationCount();
      setUnreadCount(res.data.data?.unreadCount || 0);
    } catch (e) {}
  }, [user]);

  useEffect(() => {
    fetchUnread();
    const handleNotifs = () => fetchUnread();

    window.addEventListener('notificationschanged', handleNotifs);
    const timer = setInterval(fetchUnread, 30000);

    return () => {
      window.removeEventListener('notificationschanged', handleNotifs);
      clearInterval(timer);
    };
  }, [user, fetchUnread]);

  const handleLogout = () => {
    audioEngine.playClick();
    logout();
    navigate('/login');
  };

  const handleLangToggle = () => {
    const next = lang === 'en' ? 'ta' : 'en';
    setLanguage(next);
    audioEngine.playClick();
  };

  const links = {
    STUDENT: [
      { to: '/student/dashboard',   label: t('dashboard') },
      { to: '/student/courses',     label: t('courses')   },
      { to: '/student/leaderboard', label: t('leaderboard') },
      { to: '/student/rewards',     label: t('rewards')     },
    ],
    TEACHER: [
      { to: '/teacher/dashboard', label: t('dashboard') },
      { to: '/teacher/courses',   label: t('courses')   },
      { to: '/teacher/students',  label: t('students')  },
    ],
    PARENT: [
      { to: '/parent/dashboard', label: t('dashboard') },
    ],
    ADMIN: [
      { to: '/admin/dashboard',    label: t('dashboard')    },
      { to: '/admin/students',     label: t('students')     },
      { to: '/admin/teachers',     label: t('teachers')     },
      { to: '/admin/courses',      label: t('courses')      },
      { to: '/admin/gamification', label: t('gamification') },
      { to: '/admin/reports',      label: t('reports')      },
    ],
  };

  const roleLinks = user ? (links[user.role] || []) : [];

  return (
    <>
      <OfflineStatusBar />
      <nav className="navbar">
        <div className="navbar-brand">
          <Link to="/" style={{ textDecoration: 'none', color: 'inherit', display: 'flex', alignItems: 'center', gap: 6 }}>
            <span>🌟</span> {t('appName')}
          </Link>
        </div>

        <div className="navbar-links">
          {roleLinks.map(l => (
            <Link key={l.to} to={l.to} onClick={() => audioEngine.playClick()}>{l.label}</Link>
          ))}
        </div>

        <div className="navbar-user">
          {/* Quick Language Toggle */}
          <button className="nav-icon-btn lang-btn" onClick={handleLangToggle} title="Switch Language / மொழியை மாற்றுக">
            {lang === 'en' ? 'தமிழ்' : 'EN'}
          </button>

          {/* Settings button */}
          <button
            className="nav-icon-btn"
            onClick={() => { audioEngine.playClick(); setShowSettings(true); }}
            title={t('settings')}
          >
            ⚙️
          </button>

          {/* Notifications bell button */}
          {user && (
            <button
              className="nav-icon-btn notif-bell-btn"
              onClick={() => { audioEngine.playClick(); setShowNotifs(true); }}
              title={t('notifications')}
            >
              🔔
              {unreadCount > 0 && <span className="notif-count-badge">{unreadCount}</span>}
            </button>
          )}

          {/* User Profile button with equipped avatar & frame */}
          {user && (
            <button className="profile-btn" onClick={() => { audioEngine.playClick(); setShowProfile(true); }} title="View Profile">
              {user.role === 'STUDENT' ? (
                <AvatarDisplay avatar={user.avatar || 'boy'} frame={user.profileFrame || 'none'} size={28} />
              ) : (
                <span className="profile-icon">👤</span>
              )}
              <span className="profile-name">{user.name || user.role}</span>
              <svg className="profile-caret" viewBox="0 0 10 6" width="10" height="6" fill="none">
                <path d="M1 1l4 4 4-4" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round"/>
              </svg>
            </button>
          )}

          {user && (
            <button className="logout-btn" onClick={handleLogout}>{t('logout')}</button>
          )}
        </div>
      </nav>

      {showProfile && <ProfileModal onClose={() => { setShowProfile(false); refreshProfile(); }} />}
      <NotificationDrawer isOpen={showNotifs} onClose={() => setShowNotifs(false)} />
      <SettingsModal isOpen={showSettings} onClose={() => setShowSettings(false)} />
    </>
  );
};

export default Navbar;
