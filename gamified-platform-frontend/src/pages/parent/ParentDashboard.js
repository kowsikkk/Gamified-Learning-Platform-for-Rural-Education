import { useState, useEffect } from 'react';
import { getChild, getChildProgress, getChildXp, getChildBadges } from '../../services/parentService';
import { getLevel, getLevelProgress } from '../../utils/helpers';
import './Parent.css';

const ParentDashboard = () => {
  const [child, setChild] = useState(null);
  const [xpData, setXpData] = useState(null);
  const [progress, setProgress] = useState([]);
  const [badges, setBadges] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([getChild(), getChildXp(), getChildProgress(), getChildBadges()])
      .then(([c, x, p, b]) => {
        setChild(c.data.data);
        setXpData(x.data.data);
        setProgress(p.data.data || []);
        setBadges(b.data.data || []);
      })
      .catch(err => setError(err.response?.data?.message || 'Failed to load data'))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="loading">Loading dashboard...</div>;
  if (error) return <div className="page"><div className="alert alert-error">{error}</div></div>;
  if (!child) return <div className="loading">No child linked to your account.</div>;

  const level = getLevel(xpData?.xp || child.xp || 0);
  const lvlPct = getLevelProgress(xpData?.xp || child.xp || 0);
  const completed = progress.filter(p => p.status === 'COMPLETED').length;
  const avgScore = progress.length
    ? Math.round(progress.reduce((a, p) => a + (p.score || 0), 0) / progress.length)
    : 0;

  return (
    <div className="page">
      <div className="parent-banner">
        <div>
          <h1>Parent Dashboard 👨‍👩‍👧</h1>
          <p>Monitoring {child.name}'s learning journey</p>
        </div>
      </div>

      <div className="card child-profile">
        <div className="child-avatar">👦</div>
        <div className="child-info">
          <h2>{child.name}</h2>
          <div style={{display:'flex',gap:16,flexWrap:'wrap',marginTop:8}}>
            <span>🏫 {child.school}</span>
            <span>📖 Class: {child.studentClass}</span>
            {child.village && <span>🏘️ {child.village}</span>}
          </div>
        </div>
      </div>

      <div className="grid-4" style={{marginBottom:22}}>
        <div className="stat-card" style={{borderTop:'3px solid var(--accent)'}}>
          <div className="stat-value" style={{color:'var(--accent)'}}>⚡ {xpData?.xp ?? child.xp}</div>
          <div className="stat-label">Total XP</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--amber)'}}>
          <div className="stat-value" style={{color:'var(--amber)'}}>🏆 {level}</div>
          <div className="stat-label">Level</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--green)'}}>
          <div className="stat-value" style={{color:'var(--green)'}}>✅ {completed}</div>
          <div className="stat-label">Lessons Done</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--rose)'}}>
          <div className="stat-value" style={{color:'var(--rose)'}}>🏅 {badges.length}</div>
          <div className="stat-label">Badges</div>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <h3>Learning Progress</h3>
          <div style={{marginBottom:16}}>
            <div style={{display:'flex',justifyContent:'space-between',marginBottom:6,fontSize:'0.88rem',color:'var(--text-secondary)'}}>
              <span>Level Progress</span><span style={{color:'var(--accent)'}}>{lvlPct}%</span>
            </div>
            <div className="progress-bar-wrap">
              <div className="progress-bar-fill" style={{width:`${lvlPct}%`}} />
            </div>
          </div>
          <div style={{marginBottom:16}}>
            <div style={{display:'flex',justifyContent:'space-between',marginBottom:6,fontSize:'0.88rem',color:'var(--text-secondary)'}}>
              <span>Average Quiz Score</span><span style={{color:'var(--green)'}}>{avgScore}%</span>
            </div>
            <div className="progress-bar-wrap">
              <div className="progress-bar-fill" style={{width:`${avgScore}%`,background:'linear-gradient(90deg,var(--green),#059669)'}} />
            </div>
          </div>
          <div style={{display:'flex',gap:10,flexWrap:'wrap',marginTop:16}}>
            {[
              {val:progress.length, label:'Total Lessons', color:'var(--accent)'},
              {val:completed,       label:'Completed',     color:'var(--green)'},
              {val:xpData?.coins ?? child.coins, label:'Coins', color:'var(--amber)'},
            ].map(item => (
              <div key={item.label} style={{flex:1,background:'var(--bg-surface)',border:'1px solid var(--border)',borderRadius:'var(--radius-md)',padding:12,textAlign:'center'}}>
                <div style={{fontWeight:700,fontSize:'1.3rem',color:item.color}}>{item.val}</div>
                <div style={{fontSize:'0.78rem',color:'var(--text-muted)',marginTop:3}}>{item.label}</div>
              </div>
            ))}
          </div>
        </div>

        <div className="card">
          <h3>Badges Earned 🏅</h3>
          {badges.length === 0 ? (
            <p style={{color:'var(--text-muted)'}}>No badges earned yet. Encourage {child.name} to complete quizzes!</p>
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
      </div>

      <div className="card">
        <h3>Recent Lesson Activity</h3>
        {progress.length === 0 ? (
          <p style={{color:'var(--text-muted)'}}>No lessons started yet.</p>
        ) : (
          <table>
            <thead><tr><th>Lesson</th><th>Status</th><th>Score</th><th>Date</th></tr></thead>
            <tbody>
              {progress.slice(0,10).map(p => (
                <tr key={p.progressId}>
                  <td>{p.lesson?.title || 'Lesson'}</td>
                  <td>
                    <span style={{
                      background: p.status === 'COMPLETED' ? 'var(--green-dim)' : 'var(--amber-dim)',
                      color:      p.status === 'COMPLETED' ? 'var(--green)'     : 'var(--amber)',
                      border:     p.status === 'COMPLETED' ? '1px solid rgba(52,211,153,0.3)' : '1px solid rgba(251,191,36,0.3)',
                      padding:'2px 10px', borderRadius:99, fontSize:'0.78rem', fontWeight:600
                    }}>{p.status}</span>
                  </td>
                  <td style={{fontWeight:600,color:'var(--text-primary)'}}>{p.score || 0}</td>
                  <td style={{color:'var(--text-muted)',fontSize:'0.85rem'}}>
                    {p.completedAt ? new Date(p.completedAt).toLocaleDateString() : '-'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};

export default ParentDashboard;
