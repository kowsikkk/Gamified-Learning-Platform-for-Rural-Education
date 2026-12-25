import { useState, useEffect } from 'react';
import { getStudents, getStudentProgress, getStudentAdaptive } from '../../services/teacherService';
import { getLevel } from '../../utils/helpers';
import './Teacher.css';

const TeacherStudents = () => {
  const [students, setStudents] = useState([]);
  const [selected, setSelected] = useState(null);
  const [progress, setProgress] = useState([]);
  const [adaptive, setAdaptive] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    getStudents()
      .then(r => setStudents(r.data.data || []))
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  const viewProgress = async (student) => {
    setSelected(student);
    try {
      const [pRes, aRes] = await Promise.all([
        getStudentProgress(student.studentId),
        getStudentAdaptive(student.studentId)
      ]);
      setProgress(pRes.data.data || []);
      setAdaptive(aRes.data.data || []);
    } catch {
      setProgress([]);
      setAdaptive([]);
    }
  };

  if (loading) return <div className="loading">Loading students...</div>;

  return (
    <div className="page">
      <h1>👨🎓 Student Reports</h1>
      <div className="grid-2">
        <div className="card manage-table-wrap">
          <h3 style={{marginBottom:16}}>All Students ({students.length})</h3>
          {students.length === 0 ? (
            <p style={{color:'var(--text-muted)'}}>No students registered yet.</p>
          ) : (
            <table>
              <thead><tr><th>Name</th><th>XP</th><th>Level</th><th>Action</th></tr></thead>
              <tbody>
                {students.map(s => (
                  <tr key={s.studentId}>
                    <td>
                      <div style={{fontWeight:600,color:'var(--text-primary)'}}>{s.name}</div>
                      <div style={{fontSize:'0.8rem',color:'var(--text-muted)'}}>{s.school}</div>
                    </td>
                    <td style={{color:'var(--accent)',fontWeight:600}}>⚡{s.xp}</td>
                    <td style={{color:'var(--purple)'}}>Lv.{getLevel(s.xp)}</td>
                    <td>
                      <button className="btn btn-outline" style={{padding:'4px 10px',fontSize:'0.8rem'}}
                        onClick={() => viewProgress(s)}>
                        View
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        <div className="card">
          {selected ? (
            <>
              <h3>{selected.name}'s Progress</h3>
              <div style={{display:'flex',gap:10,flexWrap:'wrap',marginBottom:16}}>
                <span style={{background:'var(--accent-dim)',color:'var(--accent)',padding:'4px 12px',borderRadius:99,fontSize:'0.82rem',fontWeight:600}}>⚡ {selected.xp} XP</span>
                <span style={{background:'var(--green-dim)',color:'var(--green)',padding:'4px 12px',borderRadius:99,fontSize:'0.82rem',fontWeight:600}}>🏆 Level {getLevel(selected.xp)}</span>
                <span style={{background:'var(--amber-dim)',color:'var(--amber)',padding:'4px 12px',borderRadius:99,fontSize:'0.82rem',fontWeight:600}}>🪙 {selected.coins} Coins</span>
              </div>
              {progress.length === 0 ? (
                <p style={{color:'var(--text-muted)'}}>No lesson progress recorded yet.</p>
              ) : (
                progress.map(p => (
                  <div key={p.progressId} style={{padding:'10px 0',borderBottom:'1px solid var(--border-light)'}}>
                    <div style={{fontWeight:600,marginBottom:4,color:'var(--text-primary)'}}>{p.lesson?.title}</div>
                    <div style={{display:'flex',gap:12,fontSize:'0.85rem',color:'var(--text-secondary)'}}>
                      <span>Status: <strong style={{color:'var(--text-primary)'}}>{p.status}</strong></span>
                      <span>Score: <strong style={{color:'var(--accent)'}}>{p.score || 0}</strong></span>
                    </div>
                  </div>
                ))
              )}

              {adaptive.length > 0 && (
                <div style={{ marginTop: 18 }}>
                  <h4 style={{ marginBottom: 8 }}>🧠 BKT Topic Mastery &amp; Adaptive Difficulty</h4>
                  {adaptive.map(rec => {
                    const pPct = rec.masteryProbability !== undefined && rec.masteryProbability !== null
                      ? Math.round(rec.masteryProbability * 100)
                      : null;
                    return (
                      <div key={rec.lessonId} style={{ padding: '8px 10px', marginBottom: 8, background: 'var(--bg-surface)', borderRadius: 8, border: '1px solid var(--border)' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.84rem', fontWeight: 600, gap: 8, flexWrap: 'wrap' }}>
                          <span>{rec.lessonTitle}</span>
                          <span style={{ color: 'var(--accent)' }}>
                            {pPct !== null ? `P(L)=${pPct}% • ` : ''}{rec.recommendedDifficulty} ({rec.action})
                          </span>
                        </div>
                        <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', marginTop: 4 }}>{rec.explanation}</div>
                      </div>
                    );
                  })}
                </div>
              )}
            </>
          ) : (
            <div style={{textAlign:'center',padding:40,color:'var(--text-muted)'}}>
              <div style={{fontSize:'3rem',marginBottom:12}}>👈</div>
              <p>Select a student to view their progress</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default TeacherStudents;
