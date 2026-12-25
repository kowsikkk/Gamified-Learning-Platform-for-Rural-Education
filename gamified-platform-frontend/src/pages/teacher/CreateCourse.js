import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { createCourse } from '../../services/teacherService';

const CreateCourse = () => {
  const [form, setForm] = useState({ title: '', description: '', difficulty: 'EASY', grade: 1 });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await createCourse(form);
      navigate('/teacher/courses');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create course');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="page">
      <button className="btn btn-outline" style={{marginBottom:16}} onClick={() => navigate('/teacher/courses')}>← Back</button>
      <h1>➕ Create New Course</h1>
      <div className="card" style={{maxWidth:500}}>
        <form onSubmit={handleSubmit}>
          {error && <div className="alert alert-error">{error}</div>}
          <div className="form-group">
            <label>Course Title *</label>
            <input placeholder="e.g. Mathematics" value={form.title}
              onChange={e => setForm({...form, title: e.target.value})} required />
          </div>
          <div className="form-group">
            <label>Description</label>
            <textarea rows={3} placeholder="Course description..." value={form.description}
              onChange={e => setForm({...form, description: e.target.value})} />
          </div>
          <div className="form-group">
            <label>Difficulty</label>
            <select value={form.difficulty} onChange={e => setForm({...form, difficulty: e.target.value})}>
              <option value="EASY">Easy</option>
              <option value="MEDIUM">Medium</option>
              <option value="HARD">Hard</option>
            </select>
          </div>
          <div className="form-group">
            <label>Grade *</label>
            <select value={form.grade} onChange={e => setForm({...form, grade: Number(e.target.value)})}>
              {[1,2,3,4,5,6,7,8].map(g => (
                <option key={g} value={g}>Grade {g}</option>
              ))}
            </select>
          </div>
          <button type="submit" className="btn btn-primary" style={{width:'100%'}} disabled={loading}>
            {loading ? 'Creating...' : 'Create Course'}
          </button>
        </form>
      </div>
    </div>
  );
};

export default CreateCourse;
