import { useState, useEffect } from 'react';
import api from '../../services/api';
import './Student.css';

const Leaderboard = () => {
  const [students, setStudents] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api.get('/leaderboard')
      .then(r => setStudents(r.data.data || []))
      .catch(() => setStudents([]))
      .finally(() => setLoading(false));
  }, []);

  const rankEmoji = (i) => {
    if (i === 0) return '🥇';
    if (i === 1) return '🥈';
    if (i === 2) return '🥉';
    return `#${i + 1}`;
  };

  if (loading) return <div className="loading">Loading leaderboard...</div>;

  return (
    <div className="page">
      <h1>🏆 Leaderboard</h1>
      <div className="card">
        {students.length === 0 ? (
          <div style={{textAlign:'center',padding:48,color:'var(--text-muted)'}}>
            <div style={{fontSize:'3rem',marginBottom:14}}>🏆</div>
            <p>Leaderboard will appear once students complete quizzes!</p>
          </div>
        ) : (
          <>
            <div style={{display:'flex',padding:'8px 16px',color:'var(--text-muted)',fontSize:'0.78rem',fontWeight:600,letterSpacing:'0.06em',textTransform:'uppercase',borderBottom:'1px solid var(--border)'}}>
              <span style={{width:56}}>Rank</span>
              <span style={{flex:1}}>Student</span>
              <span style={{width:80,textAlign:'right'}}>XP</span>
              <span style={{width:80,textAlign:'right'}}>Level</span>
            </div>
            {students.map((s, i) => (
              <div key={s.studentId} className={`leaderboard-row ${i < 3 ? `rank-${i+1}` : ''}`}>
                <div className="leaderboard-rank">{rankEmoji(i)}</div>
                <div className="leaderboard-name">{s.name}</div>
                <div className="leaderboard-xp">⚡ {s.xp}</div>
                <div style={{width:80,textAlign:'right',color:'var(--purple)',fontWeight:600,fontSize:'0.9rem'}}>Lv.{s.level}</div>
              </div>
            ))}
          </>
        )}
      </div>
    </div>
  );
};

export default Leaderboard;
