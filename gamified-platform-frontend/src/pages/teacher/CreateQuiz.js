import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { createQuiz, getCourses } from '../../services/teacherService';
import api from '../../services/api';

const CreateQuiz = () => {
  const [form, setForm] = useState({
    question: '', option1: '', option2: '', option3: '', option4: '',
    correctAnswer: '', xpReward: 20, lessonId: ''
  });
  const [courses, setCourses] = useState([]);
  const [lessons, setLessons] = useState([]);
  const [selectedCourse, setSelectedCourse] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  useEffect(() => {
    getCourses().then(r => setCourses(r.data.data || [])).catch(console.error);
  }, []);

  const handleCourseChange = (courseId) => {
    setSelectedCourse(courseId);
    setForm(f => ({...f, lessonId: ''}));
    setLessons([]);
    if (courseId) {
      // Use student/lessons which now allows TEACHER role too (fixed in SecurityConfig)
      api.get(`/student/lessons/${courseId}`)
        .then(r => setLessons(r.data.data || []))
        .catch(console.error);
    }
  };

  const set = (k, v) => setForm(f => ({...f, [k]: v}));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await createQuiz({...form, lessonId: Number(form.lessonId), xpReward: Number(form.xpReward)});
      navigate('/teacher/dashboard');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create quiz');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="page">
      <button className="btn btn-outline" style={{marginBottom:16}} onClick={() => navigate('/teacher/dashboard')}>← Back</button>
      <h1>❓ Create Quiz Question</h1>
      <div className="card" style={{maxWidth:600}}>
        <form onSubmit={handleSubmit}>
          {error && <div className="alert alert-error">{error}</div>}
          <div className="form-group">
            <label>Course</label>
            <select value={selectedCourse} onChange={e => handleCourseChange(e.target.value)} required>
              <option value="">Select course</option>
              {courses.map(c => <option key={c.courseId} value={c.courseId}>{c.title}</option>)}
            </select>
          </div>
          <div className="form-group">
            <label>Lesson *</label>
            <select value={form.lessonId} onChange={e => set('lessonId', e.target.value)} required>
              <option value="">Select lesson</option>
              {lessons.map(l => <option key={l.lessonId} value={l.lessonId}>{l.title}</option>)}
            </select>
          </div>
          <div className="form-group">
            <label>Question *</label>
            <textarea rows={2} placeholder="Enter the question..." value={form.question}
              onChange={e => set('question', e.target.value)} required />
          </div>
          <div className="grid-2">
            {['option1','option2','option3','option4'].map((opt, i) => (
              <div className="form-group" key={opt}>
                <label>Option {String.fromCharCode(65+i)}</label>
                <input placeholder={`Option ${String.fromCharCode(65+i)}`} value={form[opt]}
                  onChange={e => set(opt, e.target.value)} />
              </div>
            ))}
          </div>
          <div className="form-group">
            <label>Correct Answer * <span style={{color:'var(--text-muted)',fontWeight:400}}>(must match an option exactly)</span></label>
            <input placeholder="e.g. Option A text" value={form.correctAnswer}
              onChange={e => set('correctAnswer', e.target.value)} required />
          </div>
          <div className="form-group">
            <label>XP Reward</label>
            <input type="number" min={5} max={100} value={form.xpReward}
              onChange={e => set('xpReward', e.target.value)} />
          </div>
          <button type="submit" className="btn btn-primary" style={{width:'100%'}} disabled={loading}>
            {loading ? 'Creating...' : 'Create Quiz Question'}
          </button>
        </form>
      </div>
    </div>
  );
};

export default CreateQuiz;
