import { useState, useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { createLesson, getCourses } from '../../services/teacherService';

const CreateLesson = () => {
  const { state } = useLocation();
  const [form, setForm] = useState({
    title: '', description: '', videoUrl: '',
    courseId: state?.courseId || ''
  });
  const [courses, setCourses] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  useEffect(() => {
    getCourses().then(r => setCourses(r.data.data || [])).catch(console.error);
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await createLesson({...form, courseId: Number(form.courseId)});
      navigate('/teacher/courses');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create lesson');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="page">
      <button className="btn btn-outline" style={{marginBottom:16}} onClick={() => navigate('/teacher/courses')}>← Back</button>
      <h1>📝 Create New Lesson</h1>
      <div className="card" style={{maxWidth:500}}>
        <form onSubmit={handleSubmit}>
          {error && <div className="alert alert-error">{error}</div>}
          <div className="form-group">
            <label>Course *</label>
            <select value={form.courseId} onChange={e => setForm({...form, courseId: e.target.value})} required>
              <option value="">Select a course</option>
              {courses.map(c => <option key={c.courseId} value={c.courseId}>{c.title}</option>)}
            </select>
          </div>
          <div className="form-group">
            <label>Lesson Title *</label>
            <input placeholder="e.g. Introduction to Algebra" value={form.title}
              onChange={e => setForm({...form, title: e.target.value})} required />
          </div>
          <div className="form-group">
            <label>Description</label>
            <textarea rows={3} placeholder="Lesson content description..." value={form.description}
              onChange={e => setForm({...form, description: e.target.value})} />
          </div>
          <div className="form-group">
            <label>Video URL (optional)</label>
            <input placeholder="https://youtube.com/..." value={form.videoUrl}
              onChange={e => setForm({...form, videoUrl: e.target.value})} />
          </div>
          <button type="submit" className="btn btn-primary" style={{width:'100%'}} disabled={loading}>
            {loading ? 'Creating...' : 'Create Lesson'}
          </button>
        </form>
      </div>
    </div>
  );
};

export default CreateLesson;
