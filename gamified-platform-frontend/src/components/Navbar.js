import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import ProfileModal from './ProfileModal';
import './Navbar.css';

/* default user SVG icon */
const UserIcon = () => (
  <svg viewBox="0 0 24 24" width="18" height="18" fill="none" xmlns="http://www.w3.org/2000/svg">
    <circle cx="12" cy="8" r="4" fill="currentColor" opacity="0.9" />
    <path d="M4 20c0-4.418 3.582-8 8-8s8 3.582 8 8"
      stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" fill="none" opacity="0.7" />
  </svg>
);

const Navbar = () => {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [showProfile, setShowProfile] = useState(false);

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const links = {
    STUDENT: [
      { to: '/student/dashboard',   label: 'Dashboard'   },
      { to: '/student/courses',     label: 'Courses'     },
      { to: '/student/leaderboard', label: 'Leaderboard' },
      { to: '/student/rewards',     label: 'Rewards'     },
    ],
    TEACHER: [
      { to: '/teacher/dashboard', label: 'Dashboard' },
      { to: '/teacher/courses',   label: 'Courses'   },
      { to: '/teacher/students',  label: 'Students'  },
    ],
    PARENT: [
      { to: '/parent/dashboard', label: 'Dashboard' },
    ],
    ADMIN: [
      { to: '/admin/dashboard',    label: 'Dashboard'    },
      { to: '/admin/students',     label: 'Students'     },
      { to: '/admin/teachers',     label: 'Teachers'     },
      { to: '/admin/courses',      label: 'Courses'      },
      { to: '/admin/gamification', label: 'Gamification' },
      { to: '/admin/reports',      label: 'Reports'      },
    ],
  };

  const roleLinks = user ? (links[user.role] || []) : [];

  return (
    <>
      <nav className="navbar">
        <div className="navbar-brand">EduQuest</div>
        <div className="navbar-links">
          {roleLinks.map(l => (
            <Link key={l.to} to={l.to}>{l.label}</Link>
          ))}
        </div>
        {user && (
          <div className="navbar-user">
            <button className="profile-btn" onClick={() => setShowProfile(true)} title="View Profile">
              <span className="profile-icon"><UserIcon /></span>
              <span className="profile-name">{user.name || user.role}</span>
              <svg className="profile-caret" viewBox="0 0 10 6" width="10" height="6" fill="none">
                <path d="M1 1l4 4 4-4" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round"/>
              </svg>
            </button>
            <button className="logout-btn" onClick={handleLogout}>Logout</button>
          </div>
        )}
      </nav>

      {showProfile && <ProfileModal onClose={() => setShowProfile(false)} />}
    </>
  );
};

export default Navbar;
