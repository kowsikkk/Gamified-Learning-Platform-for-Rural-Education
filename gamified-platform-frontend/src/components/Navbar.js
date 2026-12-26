import { useState, useEffect, useCallback } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import ProfileModal from './ProfileModal';
import NotificationDrawer from './NotificationDrawer';
import SettingsModal from './SettingsModal';
import AvatarDisplay from './AvatarDisplay';
import { getUnreadNotificationCount } from '../services/notificationService';
import { useTranslation } from '../utils/i18n';
import { audioEngine } from '../utils/audioEngine';
import './Navbar.css';

const Navbar = () => {
  const { user, logout, refreshProfile } = useAuth();
  const { isReady, isOnline } = useBackendReadiness();
  const navigate = useNavigate();
  const location = useLocation();
  const { t, lang, setLanguage } = useTranslation();
  const [showProfile, setShowProfile] = useState(false);
  const [showNotifs, setShowNotifs] = useState(false);
  const [showSettings, setShowSettings] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);

  const fetchUnread = useCallback(async () => {
    if (!user || !isOnline || !isReady) return;
    if (typeof document !== 'undefined' && document.hidden) return;
    try {
      const res = await getUnreadNotificationCount();
      setUnreadCount(res.data.data?.unreadCount || 0);
    } catch {
      // Keep last known count on transient failure
    }
  }, [user, isOnline, isReady]);

  useEffect(() => {
    setMobileMenuOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (!user || !isOnline || !isReady) return undefined;

    fetchUnread();
    const handleNotifs = () => fetchUnread();
    const handleVisibility = () => {
      if (!document.hidden) fetchUnread();
    };

    window.addEventListener('notificationschanged', handleNotifs);
    document.addEventListener('visibilitychange', handleVisibility);
    const timer = setInterval(fetchUnread, 30000);

    return () => {
      window.removeEventListener('notificationschanged', handleNotifs);
      document.removeEventListener('visibilitychange', handleVisibility);
      clearInterval(timer);
    };
  }, [user, isOnline, isReady, fetchUnread]);

  const handleLogout = () => {
    audioEngine.playClick();
    setMobileMenuOpen(false);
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
      <nav className="navbar" aria-label="Main navigation">
        <div className="navbar-brand">
          <Link to="/" className="navbar-brand-link">
            <span aria-hidden="true">🌟</span>
            <span>{t('appName')}</span>
          </Link>
        </div>

        <div className="navbar-links navbar-links-desktop">
          {roleLinks.map(l => (
            <Link
              key={l.to}
              to={l.to}
              className={location.pathname === l.to ? 'active' : ''}
              onClick={() => audioEngine.playClick()}
            >
              {l.label}
            </Link>
          ))}
        </div>

        <div className="navbar-user">
          {/* Quick Language Toggle */}
          <button
            type="button"
            className="nav-icon-btn lang-btn"
            onClick={handleLangToggle}
            title="Switch Language / மொழியை மாற்றுக"
            aria-label="Switch Language"
          >
            {lang === 'en' ? 'தமிழ்' : 'EN'}
          </button>

          {/* Settings button */}
          <button
            type="button"
            className="nav-icon-btn"
            onClick={() => { audioEngine.playClick(); setShowSettings(true); }}
            title={t('settings')}
            aria-label={t('settings')}
          >
            ⚙️
          </button>

          {/* Notifications bell button */}
          {user && (
            <button
              type="button"
              className="nav-icon-btn notif-bell-btn"
              onClick={() => { audioEngine.playClick(); setShowNotifs(true); }}
              title={t('notifications')}
              aria-label={t('notifications')}
            >
              🔔
              {unreadCount > 0 && <span className="notif-count-badge">{unreadCount}</span>}
            </button>
          )}

          {/* User Profile button with equipped avatar & frame */}
          {user && (
            <button
              type="button"
              className="profile-btn"
              onClick={() => { audioEngine.playClick(); setShowProfile(true); }}
              title="View Profile"
            >
              {user.role === 'STUDENT' ? (
                <AvatarDisplay avatar={user.avatar || 'boy'} frame={user.profileFrame || 'none'} size={26} />
              ) : (
                <span className="profile-icon" aria-hidden="true">👤</span>
              )}
              <span className="profile-name">{user.name || user.role}</span>
              <svg className="profile-caret" viewBox="0 0 10 6" width="10" height="6" fill="none" aria-hidden="true">
                <path d="M1 1l4 4 4-4" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round"/>
              </svg>
            </button>
          )}

          {user && (
            <button type="button" className="logout-btn logout-btn-desktop" onClick={handleLogout}>
              {t('logout')}
            </button>
          )}

          {user && (
            <button
              type="button"
              className="nav-icon-btn mobile-menu-toggle"
              aria-label="Toggle navigation menu"
              aria-expanded={mobileMenuOpen}
              onClick={() => {
                audioEngine.playClick();
                setMobileMenuOpen(prev => !prev);
              }}
            >
              {mobileMenuOpen ? '✕' : '☰'}
            </button>
          )}
        </div>
      </nav>

      {mobileMenuOpen && user && (
        <div className="navbar-mobile-drawer" role="menu">
          <div className="navbar-mobile-links">
            {roleLinks.map(l => (
              <Link
                key={l.to}
                to={l.to}
                className={location.pathname === l.to ? 'active' : ''}
                onClick={() => {
                  audioEngine.playClick();
                  setMobileMenuOpen(false);
                }}
              >
                {l.label}
              </Link>
            ))}
          </div>
          <div className="navbar-mobile-footer">
            <button
              type="button"
              className="btn btn-outline navbar-mobile-action"
              onClick={() => {
                setMobileMenuOpen(false);
                setShowProfile(true);
              }}
            >
              👤 {user.name || t('profile')}
            </button>
            <button
              type="button"
              className="btn btn-danger navbar-mobile-action"
              onClick={handleLogout}
            >
              {t('logout')}
            </button>
          </div>
        </div>
      )}

      {showProfile && <ProfileModal onClose={() => { setShowProfile(false); refreshProfile(); }} />}
      <NotificationDrawer isOpen={showNotifs} onClose={() => setShowNotifs(false)} />
      <SettingsModal isOpen={showSettings} onClose={() => setShowSettings(false)} />
    </>
  );
};

export default Navbar;
