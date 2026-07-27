import { useState, useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { getProfile, getBadges, getProgress } from '../../services/studentService';
import { getLevel, getLevelProgress } from '../../utils/helpers';
import './Student.css';

const StudentDashboard = () => {
  const [profile, setProfile] = useState(null);
  const [badges, setBadges] = useState([]);
  const [progress, setProgress] = useState([]);
  const [loading, setLoading] = useState(true);
  const location = useLocation();

  useEffect(() => {
    setLoading(true);
    Promise.all([getProfile(), getBadges(), getProgress()])
      .then(([p, b, pr]) => {
        setProfile(p.data.data);
        setBadges(b.data.data || []);
        setProgress(pr.data.data || []);
      })
      .catch(console.error)
      .finally(() => setLoading(false));
  }, [location.key]);

  if (loading) return <div className="loading">Loading dashboard...</div>;
  if (!profile) return <div className="loading">Failed to load profile.</div>;

  const level = getLevel(profile.xp);
  const lvlProgress = getLevelProgress(profile.xp);
  const completed = progress.filter(p => p.status === 'COMPLETED').length;

  return (
    <div className="page">
      <div className="welcome-banner">
        <div>
          <h1>Welcome back, {profile.name}! 👋</h1>
          <p>Keep learning and earning XP!</p>
        </div>
        <div className="level-badge">Level {level}</div>
      </div>

      <div className="grid-4" style={{marginBottom:22}}>
        <div className="stat-card" style={{borderTop:'3px solid var(--accent)'}}>
          <div className="stat-value" style={{color:'var(--accent)'}}>⚡ {profile.xp}</div>
          <div className="stat-label">Total XP</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--amber)'}}>
          <div className="stat-value" style={{color:'var(--amber)'}}>🏆 {level}</div>
          <div className="stat-label">Current Level</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--green)'}}>
          <div className="stat-value" style={{color:'var(--green)'}}>🪙 {profile.coins}</div>
          <div className="stat-label">Coins</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--rose)'}}>
          <div className="stat-value" style={{color:'var(--rose)'}}>🏅 {badges.length}</div>
          <div className="stat-label">Badges</div>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <h3>Level Progress</h3>
          <div style={{marginBottom:8,fontSize:'0.88rem',color:'var(--text-muted)'}}>
            Level {level} → Level {level + 1}
          </div>
          <div className="progress-bar-wrap">
            <div className="progress-bar-fill" style={{width:`${lvlProgress}%`}} />
          </div>
          <div style={{textAlign:'right',fontSize:'0.8rem',color:'var(--text-muted)',marginTop:5}}>{lvlProgress}%</div>
        </div>

        <div className="card">
          <h3>Quick Stats</h3>
          <div className="quick-stat"><span>📚 Lessons Completed</span><strong>{completed}</strong></div>
          <div className="quick-stat"><span>🏫 School</span><strong>{profile.school}</strong></div>
          <div className="quick-stat"><span>📖 Class</span><strong>{profile.studentClass}</strong></div>
        </div>
      </div>

      <div className="card">
        <h3>My Badges 🏅</h3>
        {badges.length === 0 ? (
          <p style={{color:'var(--text-muted)'}}>No badges yet. Complete quizzes to earn badges!</p>
        ) : (
          <div>{badges.map(b => (
            <span key={b.id} className="badge-chip">🏆 {b.badge?.badgeName}</span>
          ))}</div>
        )}
      </div>

      <div className="card">
        <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',marginBottom:16}}>
          <h3>Continue Learning</h3>
          <Link to="/student/courses" className="btn btn-primary" style={{padding:'7px 16px',fontSize:'0.85rem'}}>
            View All Courses →
          </Link>
        </div>
        <div className="xp-guide">
          <div className="xp-item">✅ Complete Lesson <strong>+50 XP</strong></div>
          <div className="xp-item">🎯 Correct Answer <strong>+20 XP</strong></div>
          <div className="xp-item">📅 Daily Login <strong>+10 XP</strong></div>
        </div>
      </div>
    </div>
  );
};

export default StudentDashboard;
