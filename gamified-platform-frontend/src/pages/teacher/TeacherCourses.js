import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { getCourses, deleteCourse } from '../../services/teacherService';
import './Teacher.css';

const TeacherCourses = () => {
  const [courses, setCourses] = useState([]);
  const [loading, setLoading] = useState(true);

  const load = () => {
    getCourses()
      .then(r => setCourses(r.data.data || []))
      .catch(console.error)
      .finally(() => setLoading(false));
  };

  useEffect(load, []);

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this course?')) return;
    try {
      await deleteCourse(id);
      setCourses(c => c.filter(x => x.courseId !== id));
    } catch (err) {
      alert(err.response?.data?.message || 'Delete failed');
    }
  };

  if (loading) return <div className="loading">Loading courses...</div>;

  return (
    <div className="page">
      <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',marginBottom:22}}>
        <h1>📚 Manage Courses</h1>
        <Link to="/teacher/create-course" className="btn btn-primary">➕ New Course</Link>
      </div>
      <div className="card manage-table-wrap">
        {courses.length === 0 ? (
          <div style={{textAlign:'center',padding:40,color:'var(--text-muted)'}}>
            No courses yet.{' '}
            <Link to="/teacher/create-course" style={{color:'var(--accent)'}}>Create one!</Link>
          </div>
        ) : (
          <table>
            <thead>
              <tr><th>Title</th><th>Description</th><th>Difficulty</th><th>Lessons</th><th>Actions</th></tr>
            </thead>
            <tbody>
              {courses.map(c => (
                <tr key={c.courseId}>
                  <td><strong style={{color:'var(--text-primary)'}}>{c.title}</strong></td>
                  <td style={{color:'var(--text-muted)',fontSize:'0.88rem'}}>{c.description || '-'}</td>
                  <td>
                    <span style={{
                      background:'var(--purple-dim)',color:'var(--purple)',
                      border:'1px solid rgba(167,139,250,0.3)',
                      padding:'2px 10px',borderRadius:99,fontSize:'0.78rem',fontWeight:600
                    }}>{c.difficulty || 'N/A'}</span>
                  </td>
                  <td style={{color:'var(--text-secondary)'}}>{c.lessons?.length || 0}</td>
                  <td>
                    <div className="action-btns">
                      <Link to="/teacher/create-lesson" state={{courseId:c.courseId,courseTitle:c.title}}
                        className="btn btn-outline" style={{padding:'5px 12px',fontSize:'0.8rem'}}>
                        + Lesson
                      </Link>
                      <button className="btn btn-danger" style={{padding:'5px 12px',fontSize:'0.8rem'}}
                        onClick={() => handleDelete(c.courseId)}>Delete</button>
                    </div>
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

export default TeacherCourses;
