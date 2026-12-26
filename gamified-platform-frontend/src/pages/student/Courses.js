import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { getCourses, getProgress, getCertificate } from '../../services/studentService';
import { offlineStorage } from '../../utils/offlineStorage';
import { audioEngine } from '../../utils/audioEngine';
import { useTranslation } from '../../utils/i18n';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import SearchAndFilterBar from '../../components/SearchAndFilterBar';
import CertificateModal from '../../components/CertificateModal';
import './Student.css';

const Courses = () => {
  const { t } = useTranslation();
  const { isReady, isOnline } = useBackendReadiness();
  const [courses, setCourses] = useState([]);
  const [progress, setProgress] = useState([]);
  const [isCachedView, setIsCachedView] = useState(false);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [difficulty, setDifficulty] = useState('');
  const [grade, setGrade] = useState('');
  const [activeCert, setActiveCert] = useState(null);
  const [showCertModal, setShowCertModal] = useState(false);
  const navigate = useNavigate();

  useEffect(() => {
    const loadCached = async () => {
      const [cached, cachedProg] = await Promise.all([
        offlineStorage.getCachedCourses(),
        offlineStorage.getCachedProgress()
      ]);
      if (cached && cached.length > 0) {
        setCourses(cached);
        setIsCachedView(true);
      }
      if (cachedProg && cachedProg.length > 0) {
        setProgress(cachedProg);
      }
    };

    if (!isOnline || !isReady) {
      loadCached().finally(() => setLoading(false));
      return;
    }

    Promise.all([getCourses(), getProgress()])
      .then(([cRes, pRes]) => {
        const cList = cRes.data.data || [];
        const pList = pRes.data.data || [];
        setCourses(cList);
        setProgress(pList);
        setIsCachedView(false);
        offlineStorage.cacheCourses(cList);
        offlineStorage.cacheProgress(pList);
      })
      .catch(loadCached)
      .finally(() => setLoading(false));
  }, [isOnline, isReady]);

  const handleOpenCertificate = async (e, courseId) => {
    e.stopPropagation();
    audioEngine.playLevelUp();
    try {
      const res = await getCertificate(courseId);
      setActiveCert(res.data.data);
      setShowCertModal(true);
    } catch (err) {
      alert(err.response?.data?.message || 'Certificate unlocks when all lessons in this course are completed!');
    }
  };

  const diffClass = (d) => {
    if (!d) return 'diff-easy';
    const lower = d.toLowerCase();
    if (lower === 'hard') return 'diff-hard';
    if (lower === 'medium') return 'diff-medium';
    return 'diff-easy';
  };

  const filteredCourses = courses.filter(c => {
    const matchSearch = !search ||
      (c.title && c.title.toLowerCase().includes(search.toLowerCase())) ||
      (c.description && c.description.toLowerCase().includes(search.toLowerCase()));

    const matchDiff = !difficulty || (c.difficulty && c.difficulty.toUpperCase() === difficulty.toUpperCase());
    const matchGrade = !grade || (c.grade && String(c.grade) === String(grade));

    return matchSearch && matchDiff && matchGrade;
  });

  if (loading) return <div className="loading">Loading courses...</div>;

  return (
    <div className="page">
      {isCachedView && (
        <div className="cached-data-pill" role="status">
          💾 {t('cachedDataNotice')}
        </div>
      )}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
        <h1 style={{ marginBottom: 0 }}>📚 {t('courses')}</h1>
      </div>

      <SearchAndFilterBar
        searchQuery={search}
        onSearchChange={setSearch}
        selectedDifficulty={difficulty}
        onDifficultyChange={setDifficulty}
        selectedGrade={grade}
        onGradeChange={setGrade}
      />

      {filteredCourses.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: 40 }}>
          <p style={{ color: 'var(--text-muted)', fontSize: '1rem' }}>No matching courses found.</p>
        </div>
      ) : (
        <div className="grid-3">
          {filteredCourses.map(course => {
            const lessonsCount = course.lessons?.length || 0;
            const completedInCourse = (course.lessons || []).filter(l =>
              progress.some(p => p.lesson?.lessonId === l.lessonId && p.status === 'COMPLETED')
            ).length;
            const isCompleted = lessonsCount > 0 && completedInCourse === lessonsCount;

            return (
              <div
                key={course.courseId}
                className="course-card"
                onClick={() => {
                  audioEngine.playClick();
                  navigate(`/student/lessons/${course.courseId}`, { state: { courseName: course.title } });
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                  <h3>{course.title}</h3>
                  {isCompleted && (
                    <span style={{
                      background: 'rgba(16, 185, 129, 0.15)', color: '#10b981',
                      border: '1px solid #10b981', padding: '2px 8px', borderRadius: 12,
                      fontSize: '0.72rem', fontWeight: 700
                    }}>
                      ✓ 100% Done
                    </span>
                  )}
                </div>

                <div style={{ display: 'flex', gap: 6, margin: '6px 0' }}>
                  {course.difficulty && (
                    <span className={`difficulty-badge ${diffClass(course.difficulty)}`}>
                      {course.difficulty}
                    </span>
                  )}
                  {course.grade && (
                    <span className="badge-chip" style={{ fontSize: '0.75rem', padding: '2px 8px' }}>
                      Class {course.grade}
                    </span>
                  )}
                </div>

                <p>{course.description || 'Click to view lessons'}</p>

                <div style={{ margin: '10px 0' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.78rem', color: 'var(--text-secondary)', marginBottom: 4 }}>
                    <span>Progress</span>
                    <span>{completedInCourse}/{lessonsCount} lessons</span>
                  </div>
                  <div className="progress-bar-wrap" style={{ height: 6 }}>
                    <div
                      className="progress-bar-fill"
                      style={{
                        width: `${lessonsCount > 0 ? (completedInCourse / lessonsCount) * 100 : 0}%`,
                        background: isCompleted ? 'var(--green)' : 'var(--accent)'
                      }}
                    />
                  </div>
                </div>

                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 12 }}>
                  {isCompleted ? (
                    <button
                      className="btn btn-outline"
                      style={{ padding: '4px 10px', fontSize: '0.76rem', borderColor: '#f59e0b', color: '#f59e0b' }}
                      onClick={(e) => handleOpenCertificate(e, course.courseId)}
                    >
                      📜 {t('viewCertificate')}
                    </button>
                  ) : (
                    <span style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                      📖 {lessonsCount} Lessons
                    </span>
                  )}
                  <span style={{ color: 'var(--accent)', fontSize: '0.85rem', fontWeight: 600 }}>Start →</span>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {showCertModal && (
        <CertificateModal
          certificate={activeCert}
          isOpen={showCertModal}
          onClose={() => setShowCertModal(false)}
        />
      )}
    </div>
  );
};

export default Courses;
