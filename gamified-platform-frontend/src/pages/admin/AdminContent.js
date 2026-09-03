import { useEffect, useState } from 'react';
import adminService from '../../services/adminService';
import { AdminSidebar } from './AdminDashboard';
import './Admin.css';

const AdminContent = () => {
  const [tab, setTab] = useState('lessons');
  const [lessons, setLessons] = useState([]);
  const [quizzes, setQuizzes] = useState([]);
  const [search, setSearch] = useState('');

  useEffect(() => {
    adminService.getLessons().then(r => setLessons(r.data.data)).catch(() => {});
    adminService.getQuizzes().then(r => setQuizzes(r.data.data)).catch(() => {});
  }, []);

  const deleteLesson = async (id) => {
    if (!window.confirm('Delete this lesson?')) return;
    await adminService.deleteLesson(id);
    setLessons(prev => prev.filter(l => l.lessonId !== id));
  };

  const deleteQuiz = async (id) => {
    if (!window.confirm('Delete this quiz question?')) return;
    await adminService.deleteQuiz(id);
    setQuizzes(prev => prev.filter(q => q.quizId !== id));
  };

  const q = search.toLowerCase();
  const filteredLessons = lessons.filter(l => l.title?.toLowerCase().includes(q));
  const filteredQuizzes = quizzes.filter(qz => qz.question?.toLowerCase().includes(q));

  return (
    <div className="page">
      <div className="admin-banner">
        <h1>Content Management</h1>
        <p>Manage lessons, videos and quiz questions</p>
      </div>
      <div className="admin-layout">
        <AdminSidebar />
        <div className="admin-content">
          <div style={{ display: 'flex', gap: 10, marginBottom: 18 }}>
            <button className={`btn ${tab === 'lessons' ? 'btn-primary' : 'btn-outline'}`} onClick={() => setTab('lessons')}>
              Lessons ({lessons.length})
            </button>
            <button className={`btn ${tab === 'quizzes' ? 'btn-primary' : 'btn-outline'}`} onClick={() => setTab('quizzes')}>
              Quiz Questions ({quizzes.length})
            </button>
          </div>

          <div className="search-bar">
            <input placeholder={`Search ${tab}...`} value={search} onChange={e => setSearch(e.target.value)} />
          </div>

          {tab === 'lessons' && (
            <div className="card">
              <h3>Lessons</h3>
              <div style={{ overflowX: 'auto' }}>
                <table>
                  <thead>
                    <tr><th>ID</th><th>Title</th><th>Course</th><th>Game</th><th>Video</th><th>Actions</th></tr>
                  </thead>
                  <tbody>
                    {filteredLessons.map(l => (
                      <tr key={l.lessonId}>
                        <td>{l.lessonId}</td>
                        <td style={{ fontWeight: 600 }}>{l.title}</td>
                        <td>{l.course?.title || '—'}</td>
                        <td>
                          <span style={{ color: 'var(--accent)', fontWeight: 600, fontSize: '0.82rem' }}>
                            {l.gameType ? l.gameType.replace('_', ' ') : '—'}
                          </span>
                        </td>
                        <td>
                          {l.videoUrl
                            ? <a href={l.videoUrl} target="_blank" rel="noreferrer" style={{ color: 'var(--accent)' }}>Watch</a>
                            : <span style={{ color: 'var(--text-muted)' }}>No video</span>}
                        </td>
                        <td>
                          <button className="btn-del" onClick={() => deleteLesson(l.lessonId)}>Delete</button>
                        </td>
                      </tr>
                    ))}
                    {filteredLessons.length === 0 && (
                      <tr><td colSpan={6} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No lessons found</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {tab === 'quizzes' && (
            <div className="card">
              <h3>Quiz Questions</h3>
              <div style={{ overflowX: 'auto' }}>
                <table>
                  <thead>
                    <tr><th>ID</th><th>Question</th><th>Correct Answer</th><th>XP</th><th>Lesson</th><th>Actions</th></tr>
                  </thead>
                  <tbody>
                    {filteredQuizzes.map(qz => (
                      <tr key={qz.quizId}>
                        <td>{qz.quizId}</td>
                        <td style={{ maxWidth: 260 }}>{qz.question}</td>
                        <td style={{ color: 'var(--green)', fontWeight: 600 }}>{qz.correctAnswer}</td>
                        <td style={{ color: 'var(--amber)' }}>{qz.xpReward}</td>
                        <td>{qz.lesson?.title || '—'}</td>
                        <td>
                          <button className="btn-del" onClick={() => deleteQuiz(qz.quizId)}>Delete</button>
                        </td>
                      </tr>
                    ))}
                    {filteredQuizzes.length === 0 && (
                      <tr><td colSpan={6} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No quiz questions found</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default AdminContent;
