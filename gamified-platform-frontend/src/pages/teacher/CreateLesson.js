import { useState, useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { createLesson, getCourses } from '../../services/teacherService';

const GAME_TYPES = [
  { value: 'BALLOON_POP',      label: '🎈 Balloon Pop',       desc: 'Pop the balloon with the correct answer' },
  { value: 'TREASURE_HUNT',    label: '🗺️ Treasure Hunt',     desc: 'Unlock checkpoints with correct answers' },
  { value: 'WORD_BUILDER',     label: '🔤 Word Builder',       desc: 'Arrange scrambled letters to form words' },
  { value: 'MEMORY_MATCH',     label: '🃏 Memory Match',       desc: 'Match pairs of related cards' },
  { value: 'PUZZLE_CHALLENGE', label: '🧩 Puzzle Challenge',   desc: 'Match questions with shuffled answers' },
];

const CreateLesson = () => {
  const { state } = useLocation();
  const [form, setForm] = useState({
    title: '', description: '', videoUrl: '',
    courseId: state?.courseId || '',
    gameType: 'BALLOON_POP',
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
      await createLesson({ ...form, courseId: Number(form.courseId) });
      navigate('/teacher/courses');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create lesson');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="page">
      <button className="btn btn-outline" style={{ marginBottom: 16 }} onClick={() => navigate('/teacher/courses')}>← Back</button>
      <h1>📝 Create New Lesson</h1>
      <div className="card" style={{ maxWidth: 560 }}>
        <form onSubmit={handleSubmit}>
          {error && <div className="alert alert-error">{error}</div>}
          <div className="form-group">
            <label>Course *</label>
            <select value={form.courseId} onChange={e => setForm({ ...form, courseId: e.target.value })} required>
              <option value="">Select a course</option>
              {courses.map(c => <option key={c.courseId} value={c.courseId}>{c.title}</option>)}
            </select>
          </div>
          <div className="form-group">
            <label>Lesson Title *</label>
            <input placeholder="e.g. Introduction to Algebra" value={form.title}
              onChange={e => setForm({ ...form, title: e.target.value })} required />
          </div>
          <div className="form-group">
            <label>Description</label>
            <textarea rows={3} placeholder="Lesson content description..." value={form.description}
              onChange={e => setForm({ ...form, description: e.target.value })} />
          </div>
          <div className="form-group">
            <label>Video URL (optional)</label>
            <input placeholder="https://youtube.com/..." value={form.videoUrl}
              onChange={e => setForm({ ...form, videoUrl: e.target.value })} />
          </div>

          <div className="form-group">
            <label>🎮 Game Template *</label>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10, marginTop: 4 }}>
              {GAME_TYPES.map(g => (
                <div key={g.value}
                  onClick={() => setForm({ ...form, gameType: g.value })}
                  style={{
                    padding: '12px 14px',
                    borderRadius: 'var(--radius-md)',
                    border: `2px solid ${form.gameType === g.value ? 'var(--accent)' : 'var(--border)'}`,
                    background: form.gameType === g.value ? 'var(--accent-dim)' : 'var(--bg-surface)',
                    cursor: 'pointer',
                    transition: 'all 0.18s',
                  }}>
                  <div style={{ fontWeight: 700, fontSize: '0.88rem', color: form.gameType === g.value ? 'var(--accent)' : 'var(--text-primary)', marginBottom: 3 }}>
                    {g.label}
                  </div>
                  <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>{g.desc}</div>
                </div>
              ))}
            </div>
          </div>

          <button type="submit" className="btn btn-primary" style={{ width: '100%', marginTop: 8 }} disabled={loading}>
            {loading ? 'Creating...' : 'Create Lesson'}
          </button>
        </form>
      </div>
    </div>
  );
};

export default CreateLesson;
