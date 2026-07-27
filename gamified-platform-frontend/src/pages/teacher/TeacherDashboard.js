import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { getCourses, getStudents } from '../../services/teacherService';
import './Teacher.css';

const TeacherDashboard = () => {
  const [courses, setCourses] = useState([]);
  const [students, setStudents] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([getCourses(), getStudents()])
      .then(([c, s]) => { setCourses(c.data.data || []); setStudents(s.data.data || []); })
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="loading">Loading dashboard...</div>;

  const avgXp = students.length
    ? Math.round(students.reduce((a, s) => a + (s.xp || 0), 0) / students.length)
    : 0;

  return (
    <div className="page">
      <div className="teacher-banner">
        <div>
          <h1>Teacher Dashboard 👨‍🏫</h1>
          <p>Manage courses, lessons, and track student progress</p>
        </div>
      </div>

      <div className="grid-4" style={{marginBottom:22}}>
        <div className="stat-card" style={{borderTop:'3px solid var(--accent)'}}>
          <div className="stat-value" style={{color:'var(--accent)'}}>📚 {courses.length}</div>
          <div className="stat-label">Total Courses</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--green)'}}>
          <div className="stat-value" style={{color:'var(--green)'}}>👨‍🎓 {students.length}</div>
          <div className="stat-label">Students</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--amber)'}}>
          <div className="stat-value" style={{color:'var(--amber)'}}>⚡ {avgXp}</div>
          <div className="stat-label">Avg Student XP</div>
        </div>
        <div className="stat-card" style={{borderTop:'3px solid var(--purple)'}}>
          <div className="stat-value" style={{color:'var(--purple)'}}>
            {students.length > 0 ? Math.round(students.reduce((a,s)=>a+(s.level||1),0)/students.length) : 0}
          </div>
          <div className="stat-label">Avg Level</div>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <h3>Quick Actions</h3>
          <div style={{display:'flex',flexDirection:'column',gap:10}}>
            <Link to="/teacher/courses" className="btn btn-primary">📚 Manage Courses</Link>
            <Link to="/teacher/create-course" className="btn btn-outline">➕ Create New Course</Link>
            <Link to="/teacher/create-lesson" className="btn btn-outline">📝 Create Lesson</Link>
            <Link to="/teacher/create-quiz" className="btn btn-outline">❓ Create Quiz</Link>
          </div>
        </div>

        <div className="card">
          <h3>Top Students</h3>
          {students.length === 0 ? (
            <p style={{color:'var(--text-muted)'}}>No students registered yet.</p>
          ) : (
            [...students].sort((a,b) => (b.xp||0)-(a.xp||0)).slice(0,5).map((s,i) => (
              <div key={s.studentId} style={{display:'flex',alignItems:'center',gap:12,padding:'9px 0',borderBottom:'1px solid var(--border-light)'}}>
                <span style={{fontWeight:700,color:'var(--accent)',width:24}}>#{i+1}</span>
                <span style={{flex:1,color:'var(--text-primary)'}}>{s.name}</span>
                <span style={{color:'var(--accent)',fontWeight:600}}>⚡{s.xp}</span>
                <span style={{color:'var(--purple)',fontSize:'0.85rem'}}>Lv.{s.level}</span>
              </div>
            ))
          )}
        </div>
      </div>

      <div className="card">
        <h3>Class Performance Overview</h3>
        {courses.length === 0 ? (
          <p style={{color:'var(--text-muted)'}}>No courses created yet.</p>
        ) : (
          <div className="grid-3">
            {courses.map(c => (
              <div key={c.courseId} style={{background:'var(--bg-surface)',border:'1px solid var(--border)',borderRadius:'var(--radius-md)',padding:16}}>
                <div style={{fontWeight:600,marginBottom:8,color:'var(--text-primary)'}}>{c.title}</div>
                <div style={{fontSize:'0.85rem',color:'var(--text-muted)',marginBottom:10}}>
                  {c.lessons?.length || 0} Lessons
                </div>
                <div className="progress-bar-wrap">
                  <div className="progress-bar-fill" style={{width:'70%'}} />
                </div>
                <div style={{fontSize:'0.8rem',color:'var(--text-muted)',marginTop:5}}>Avg: 70%</div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

export default TeacherDashboard;
