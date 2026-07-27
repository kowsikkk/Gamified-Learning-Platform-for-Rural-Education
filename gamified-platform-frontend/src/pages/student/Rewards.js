import { useState, useEffect } from 'react';
import { getProfile, getBadges } from '../../services/studentService';
import { getLevel, getLevelProgress } from '../../utils/helpers';
import './Student.css';

const BADGE_CATALOG = [
  { name: 'Beginner',          icon: '🌱', desc: 'Complete your first quiz' },
  { name: 'Perfect Score',     icon: '💯', desc: 'Score 100% on a quiz' },
  { name: 'Learning Champion', icon: '🏆', desc: 'Complete 10 lessons' },
  { name: 'Quiz Master',       icon: '🎯', desc: 'Answer 50 questions correctly' },
  { name: 'Streak Hero',       icon: '🔥', desc: 'Login 7 days in a row' },
];

const LEVELS = [
  { level: 1, xp: '0–100',    label: 'Beginner'  },
  { level: 2, xp: '101–300',  label: 'Explorer'  },
  { level: 3, xp: '301–600',  label: 'Achiever'  },
  { level: 4, xp: '601–1000', label: 'Champion'  },
  { level: 5, xp: '1000+',    label: 'Legend'    },
];

const Rewards = () => {
  const [profile, setProfile] = useState(null);
  const [badges, setBadges] = useState([]);

  useEffect(() => {
    Promise.all([getProfile(), getBadges()])
      .then(([p, b]) => { setProfile(p.data.data); setBadges(b.data.data || []); })
      .catch(console.error);
  }, []);

  const earnedNames = badges.map(b => b.badge?.badgeName);
  const level  = profile ? getLevel(profile.xp) : 1;
  const lvlPct = profile ? getLevelProgress(profile.xp) : 0;

  return (
    <div className="page">
      <h1>🎁 Rewards &amp; Achievements</h1>

      {profile && (
        <div className="card" style={{
          background:'linear-gradient(135deg, #1a2d4a 0%, #1e3a5f 100%)',
          border:'1px solid rgba(74,144,217,0.3)',
          marginBottom:22
        }}>
          <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',flexWrap:'wrap',gap:16}}>
            <div>
              <div style={{fontSize:'0.82rem',color:'var(--text-secondary)',marginBottom:4,letterSpacing:'0.04em',textTransform:'uppercase'}}>Current Level</div>
              <div style={{fontSize:'2.4rem',fontWeight:700,color:'var(--text-primary)'}}>Level {level}</div>
              <div style={{color:'var(--accent)',fontWeight:600}}>{LEVELS[level-1]?.label}</div>
            </div>
            <div style={{textAlign:'center'}}>
              <div style={{fontSize:'2rem',fontWeight:700,color:'var(--accent)'}}>⚡ {profile.xp}</div>
              <div style={{color:'var(--text-muted)',fontSize:'0.85rem'}}>Total XP</div>
            </div>
            <div style={{textAlign:'center'}}>
              <div style={{fontSize:'2rem',fontWeight:700,color:'var(--amber)'}}>🪙 {profile.coins}</div>
              <div style={{color:'var(--text-muted)',fontSize:'0.85rem'}}>Coins</div>
            </div>
          </div>
          <div style={{marginTop:18}}>
            <div style={{fontSize:'0.82rem',color:'var(--text-secondary)',marginBottom:7}}>Progress to Level {level + 1}</div>
            <div className="progress-bar-wrap">
              <div className="progress-bar-fill" style={{width:`${lvlPct}%`}} />
            </div>
            <div style={{textAlign:'right',fontSize:'0.78rem',color:'var(--text-muted)',marginTop:5}}>{lvlPct}%</div>
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <h3>🏅 My Badges</h3>
          {badges.length === 0 ? (
            <p style={{color:'var(--text-muted)',fontSize:'0.9rem'}}>No badges yet. Keep learning!</p>
          ) : (
            badges.map(b => (
              <div key={b.id} style={{display:'flex',alignItems:'center',gap:12,padding:'10px 0',borderBottom:'1px solid var(--border-light)'}}>
                <span style={{fontSize:'1.4rem'}}>🏆</span>
                <div>
                  <div style={{fontWeight:600,color:'var(--text-primary)'}}>{b.badge?.badgeName}</div>
                  <div style={{fontSize:'0.8rem',color:'var(--text-muted)'}}>{b.badge?.description}</div>
                </div>
              </div>
            ))
          )}
        </div>

        <div className="card">
          <h3>🎯 Badge Catalog</h3>
          {BADGE_CATALOG.map(b => (
            <div key={b.name} style={{
              display:'flex', alignItems:'center', gap:12,
              padding:'10px 0', borderBottom:'1px solid var(--border-light)',
              opacity: earnedNames.includes(b.name) ? 1 : 0.45,
              transition:'opacity 0.2s'
            }}>
              <span style={{fontSize:'1.4rem'}}>{b.icon}</span>
              <div style={{flex:1}}>
                <div style={{fontWeight:600,color:'var(--text-primary)'}}>{b.name}</div>
                <div style={{fontSize:'0.8rem',color:'var(--text-muted)'}}>{b.desc}</div>
              </div>
              {earnedNames.includes(b.name) && (
                <span style={{color:'var(--green)',fontWeight:700,fontSize:'1.1rem'}}>✓</span>
              )}
            </div>
          ))}
        </div>
      </div>

      <div className="card">
        <h3>📊 Level System</h3>
        <div style={{display:'flex',gap:10,flexWrap:'wrap'}}>
          {LEVELS.map(l => (
            <div key={l.level} style={{
              flex:1, minWidth:110, padding:'16px 12px', borderRadius:'var(--radius-md)', textAlign:'center',
              background:  level === l.level ? 'linear-gradient(135deg,var(--accent),#2563eb)' : 'var(--bg-surface)',
              border:      level === l.level ? '1px solid var(--accent)' : '1px solid var(--border)',
              boxShadow:   level === l.level ? '0 0 16px var(--accent-glow)' : 'none',
              transition:  'all 0.2s'
            }}>
              <div style={{fontSize:'1.4rem',fontWeight:700,color: level === l.level ? '#fff' : 'var(--accent)'}}>Lv.{l.level}</div>
              <div style={{fontWeight:600,marginBottom:4,color: level === l.level ? '#fff' : 'var(--text-primary)'}}>{l.label}</div>
              <div style={{fontSize:'0.78rem',color: level === l.level ? 'rgba(255,255,255,0.7)' : 'var(--text-muted)'}}>{l.xp} XP</div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

export default Rewards;
