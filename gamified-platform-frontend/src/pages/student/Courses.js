import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { getCourses } from '../../services/studentService';
import './Student.css';

const Courses = () => {
  const [courses, setCourses] = useState([]);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  useEffect(() => {
    getCourses()
      .then(r => setCourses(r.data.data || []))
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="loading">Loading courses...</div>;

  const diffClass = (d) => {
    if (!d) return 'diff-easy';
    const lower = d.toLowerCase();
    if (lower === 'hard') return 'diff-hard';
    if (lower === 'medium') return 'diff-medium';
    return 'diff-easy';
  };

  return (
    <div className="page">
      <h1>📚 My Courses</h1>
      {courses.length === 0 ? (
        <div className="card" style={{textAlign:'center',padding:40}}>
          <p style={{color:'var(--text-muted)',fontSize:'1rem'}}>No courses available yet. Check back soon!</p>
        </div>
      ) : (
        <div className="grid-3">
          {courses.map(course => (
            <div key={course.courseId} className="course-card"
              onClick={() => navigate(`/student/lessons/${course.courseId}`, {state:{courseName:course.title}})}>
              <h3>{course.title}</h3>
              {course.difficulty && (
                <span className={`difficulty-badge ${diffClass(course.difficulty)}`}>
                  {course.difficulty}
                </span>
              )}
              <p>{course.description || 'Click to view lessons'}</p>
              <div style={{display:'flex',justifyContent:'space-between',alignItems:'center'}}>
                <span style={{fontSize:'0.85rem',color:'var(--text-muted)'}}>
                  📖 {course.lessons?.length || 0} Lessons
                </span>
                <span style={{color:'var(--accent)',fontSize:'0.85rem',fontWeight:600}}>Start →</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export default Courses;
