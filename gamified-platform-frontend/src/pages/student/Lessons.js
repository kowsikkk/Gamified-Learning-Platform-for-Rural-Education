import { useState, useEffect } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import { getLessons } from '../../services/studentService';
import './Student.css';

const Lessons = () => {
  const { courseId } = useParams();
  const { state } = useLocation();
  const [lessons, setLessons] = useState([]);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  useEffect(() => {
    getLessons(courseId)
      .then(r => setLessons(r.data.data || []))
      .catch(console.error)
      .finally(() => setLoading(false));
  }, [courseId]);

  if (loading) return <div className="loading">Loading lessons...</div>;

  return (
    <div className="page">
      <button className="btn btn-outline" style={{marginBottom:16}} onClick={() => navigate('/student/courses')}>
        ← Back to Courses
      </button>
      <h1>📖 {state?.courseName || 'Course Lessons'}</h1>
      {lessons.length === 0 ? (
        <div className="card" style={{textAlign:'center',padding:40}}>
          <p style={{color:'var(--text-muted)'}}>No lessons available for this course yet.</p>
        </div>
      ) : (
        <div className="card">
          {lessons.map((lesson, idx) => (
            <div key={lesson.lessonId} className="lesson-item"
              onClick={() => navigate(`/student/quiz/${lesson.lessonId}`, {state:{lessonName:lesson.title}})}>
              <div className="lesson-icon">📝</div>
              <div className="lesson-info">
                <h4>Lesson {idx + 1}: {lesson.title}</h4>
                <p>{lesson.description || 'Click to start lesson and quiz'}</p>
                {lesson.videoUrl && (
                  <a href={lesson.videoUrl} target="_blank" rel="noreferrer"
                    onClick={e => e.stopPropagation()}
                    style={{color:'var(--accent)',fontSize:'0.8rem'}}>
                    🎥 Watch Video
                  </a>
                )}
              </div>
              <span style={{color:'var(--accent)',fontWeight:600}}>Start Quiz →</span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export default Lessons;
