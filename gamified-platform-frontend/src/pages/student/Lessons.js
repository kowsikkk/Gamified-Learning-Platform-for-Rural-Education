import { useState, useEffect, useCallback } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import { getLessons, getProgress, downloadLesson, getAdaptiveOverview } from '../../services/studentService';
import { offlineStorage } from '../../utils/offlineStorage';
import { audioEngine } from '../../utils/audioEngine';
import { useTranslation } from '../../utils/i18n';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import SearchAndFilterBar from '../../components/SearchAndFilterBar';
import AIDoubtAssistantModal from '../../components/AIDoubtAssistantModal';
import AIStoryModal from '../../components/AIStoryModal';
import AIReadingAssistantBar from '../../components/AIReadingAssistantBar';
import './Student.css';

const GAME_ICONS = {
  BALLOON_POP:      '🎈',
  TREASURE_HUNT:    '🗺️',
  WORD_BUILDER:     '🔤',
  MEMORY_MATCH:     '🃏',
  PUZZLE_CHALLENGE: '🧩',
};

const GAME_LABELS = {
  BALLOON_POP:      'Balloon Pop',
  TREASURE_HUNT:    'Treasure Hunt',
  WORD_BUILDER:     'Word Builder',
  MEMORY_MATCH:     'Memory Match',
  PUZZLE_CHALLENGE: 'Puzzle Challenge',
};

const Lessons = () => {
  const { t } = useTranslation();
  const { isReady, isOnline } = useBackendReadiness();
  const { courseId } = useParams();
  const { state } = useLocation();
  const [lessons, setLessons] = useState([]);
  const [progressList, setProgressList] = useState([]);
  const [downloadedMap, setDownloadedMap] = useState({});
  const [adaptiveMap, setAdaptiveMap] = useState({});
  const [downloadingId, setDownloadingId] = useState(null);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [showOfflineOnly, setShowOfflineOnly] = useState(false);
  const [loading, setLoading] = useState(true);

  // AI Feature States
  const [aiActiveLesson, setAiActiveLesson] = useState(null);
  const [showAiChat, setShowAiChat] = useState(false);
  const [showAiStory, setShowAiStory] = useState(false);
  const [showAiReader, setShowAiReader] = useState(false);

  const navigate = useNavigate();

  const refreshDownloaded = useCallback(async () => {
    try {
      const dls = await offlineStorage.getDownloadedLessons();
      const map = {};
      dls.forEach(d => { map[d.lessonId] = true; });
      setDownloadedMap(map);
    } catch (e) {}
  }, []);

  useEffect(() => {
    refreshDownloaded();

    const loadOfflineLessons = async () => {
      const [dls, cachedProg] = await Promise.all([
        offlineStorage.getDownloadedLessons(),
        offlineStorage.getCachedProgress()
      ]);
      const courseLessons = dls
        .filter(d => String(d.bundle?.courseId) === String(courseId))
        .map(d => d.bundle.lesson);
      if (courseLessons.length > 0) {
        setLessons(courseLessons);
      }
      if (cachedProg && cachedProg.length > 0) {
        setProgressList(cachedProg);
      }
    };

    if (!isOnline || !isReady) {
      loadOfflineLessons().finally(() => setLoading(false));
      return;
    }

    Promise.all([getLessons(courseId), getProgress()])
      .then(([lRes, pRes]) => {
        setLessons(lRes.data.data || []);
        const pList = pRes.data.data || [];
        setProgressList(pList);
        offlineStorage.cacheProgress(pList);
        getAdaptiveOverview()
          .then(aRes => {
            const map = {};
            (aRes.data?.data || []).forEach(r => { map[r.lessonId] = r; });
            setAdaptiveMap(map);
          })
          .catch(() => {});
      })
      .catch(loadOfflineLessons)
      .finally(() => setLoading(false));
  }, [courseId, refreshDownloaded, isOnline, isReady]);

  const handleDownload = async (e, lesson) => {
    e.stopPropagation();
    const lId = lesson.lessonId;
    setDownloadingId(lId);
    try {
      const res = await downloadLesson(lId);
      const bundle = res.data.data;
      await offlineStorage.saveLessonBundle(bundle);
      audioEngine.playCoin();
      await refreshDownloaded();
    } catch (err) {
      alert('Failed to download lesson package. Please check network.');
    } finally {
      setDownloadingId(null);
    }
  };

  const handleDeleteDownload = async (e, lessonId) => {
    e.stopPropagation();
    await offlineStorage.deleteDownloadedLesson(lessonId);
    audioEngine.playClick();
    await refreshDownloaded();
  };

  if (loading) return <div className="loading">Loading lessons...</div>;

  const filteredLessons = lessons.filter(l => {
    const isDownloaded = !!downloadedMap[l.lessonId];
    if (showOfflineOnly && !isDownloaded) return false;

    const prog = progressList.find(p => p.lesson?.lessonId === l.lessonId);
    const isCompleted = prog && prog.status === 'COMPLETED';

    if (statusFilter === 'COMPLETED' && !isCompleted) return false;
    if (statusFilter === 'PENDING' && isCompleted) return false;

    if (search) {
      const q = search.toLowerCase();
      const matchTitle = l.title && l.title.toLowerCase().includes(q);
      const matchDesc = l.description && l.description.toLowerCase().includes(q);
      const matchGame = l.gameType && l.gameType.toLowerCase().includes(q);
      if (!matchTitle && !matchDesc && !matchGame) return false;
    }

    return true;
  });

  return (
    <div className="page">
      <button className="btn btn-outline" style={{ marginBottom: 16 }} onClick={() => navigate('/student/courses')}>
        ← {t('backToCourses')}
      </button>

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <h1>📖 {state?.courseName || t('lessonLessons')}</h1>
      </div>

      <SearchAndFilterBar
        searchQuery={search}
        onSearchChange={setSearch}
        selectedStatus={statusFilter}
        onStatusChange={setStatusFilter}
        showOfflineOnly={showOfflineOnly}
        onOfflineOnlyChange={setShowOfflineOnly}
      />

      {filteredLessons.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: 40 }}>
          <p style={{ color: 'var(--text-muted)' }}>No matching lessons found.</p>
        </div>
      ) : (
        <div className="card" style={{ padding: '8px 16px' }}>
          {filteredLessons.map((lesson, idx) => {
            const icon = GAME_ICONS[lesson.gameType] || '🎮';
            const gameLabel = GAME_LABELS[lesson.gameType] || 'Quiz';
            const isDownloaded = !!downloadedMap[lesson.lessonId];
            const prog = progressList.find(p => p.lesson?.lessonId === lesson.lessonId);
            const isCompleted = prog && prog.status === 'COMPLETED';

            return (
              <div
                key={lesson.lessonId}
                className="lesson-item"
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 14,
                  padding: '14px 12px',
                  borderBottom: '1px solid var(--border-light, rgba(255,255,255,0.06))',
                  cursor: 'pointer'
                }}
                onClick={() => {
                  audioEngine.playClick();
                  navigate(`/student/quiz/${lesson.lessonId}`, {
                    state: {
                      lessonName: lesson.title,
                      gameType: lesson.gameType,
                      recommendedDifficulty: adaptiveMap[lesson.lessonId]?.recommendedDifficulty,
                      masteryProbability: adaptiveMap[lesson.lessonId]?.masteryProbability
                    }
                  });
                }}
              >
                <div className="lesson-icon" style={{ fontSize: '1.8rem' }}>{icon}</div>

                <div className="lesson-info" style={{ flex: 1 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                    <h4 style={{ margin: 0, fontSize: '0.98rem' }}>Lesson {idx + 1}: {lesson.title}</h4>
                    {isCompleted && (
                      <span style={{ color: 'var(--green)', fontSize: '0.78rem', fontWeight: 700 }}>
                        ✓ {prog.score}% Done
                      </span>
                    )}
                    {isDownloaded && (
                      <span style={{
                        background: 'rgba(59, 130, 246, 0.15)', color: 'var(--accent)',
                        border: '1px solid var(--accent)', padding: '2px 8px', borderRadius: 12,
                        fontSize: '0.72rem', fontWeight: 600
                      }}>
                        ✓ {t('downloaded')}
                      </span>
                    )}
                    {adaptiveMap[lesson.lessonId] && (
                      <span
                        title={adaptiveMap[lesson.lessonId].explanation}
                        style={{
                          background: 'rgba(139, 92, 246, 0.15)', color: '#a78bfa',
                          border: '1px solid rgba(167, 139, 250, 0.5)', padding: '2px 8px', borderRadius: 12,
                          fontSize: '0.72rem', fontWeight: 600
                        }}
                      >
                        🧠 BKT {Math.round((adaptiveMap[lesson.lessonId].masteryProbability ?? 0.25) * 100)}% • {adaptiveMap[lesson.lessonId].recommendedDifficulty}
                      </span>
                    )}
                  </div>

                  <p style={{ margin: '4px 0', fontSize: '0.84rem', color: 'var(--text-secondary)' }}>
                    {lesson.description || 'Interactive educational game challenge'}
                  </p>

                  <div style={{ display: 'flex', gap: 8, alignItems: 'center', marginTop: 8, flexWrap: 'wrap' }}>
                    {lesson.videoUrl && (
                      <a
                        href={lesson.videoUrl}
                        target="_blank"
                        rel="noreferrer"
                        onClick={e => e.stopPropagation()}
                        style={{ color: 'var(--accent)', fontSize: '0.78rem' }}
                      >
                        🎥 Watch Video
                      </a>
                    )}

                    {/* Download for offline button */}
                    {isDownloaded ? (
                      <button
                        className="btn btn-outline"
                        style={{ padding: '4px 10px', fontSize: '0.74rem', borderColor: 'var(--border)' }}
                        onClick={(e) => handleDeleteDownload(e, lesson.lessonId)}
                        title="Remove offline copy"
                      >
                        🗑️ Remove Download
                      </button>
                    ) : (
                      <button
                        className="btn btn-outline"
                        style={{ padding: '4px 10px', fontSize: '0.74rem', color: 'var(--accent)', borderColor: 'var(--accent)' }}
                        onClick={(e) => handleDownload(e, lesson)}
                        disabled={downloadingId === lesson.lessonId || !isOnline || !isReady}
                        title={!isOnline || !isReady ? t('serverWakingDisabledHint') : undefined}
                      >
                        {downloadingId === lesson.lessonId ? t('downloading') : `📥 ${t('downloadForOffline')}`}
                      </button>
                    )}

                    {/* AI Learning Buttons */}
                    <button
                      className="btn btn-outline"
                      style={{ padding: '3px 10px', fontSize: '0.74rem', color: '#38bdf8', borderColor: 'rgba(56, 189, 248, 0.4)' }}
                      onClick={(e) => {
                        e.stopPropagation();
                        setAiActiveLesson(lesson);
                        setShowAiChat(true);
                      }}
                      title="Ask doubts to Vidyabot AI"
                    >
                      🤖 Ask AI
                    </button>

                    <button
                      className="btn btn-outline"
                      style={{ padding: '3px 10px', fontSize: '0.74rem', color: '#a855f7', borderColor: 'rgba(168, 85, 247, 0.4)' }}
                      onClick={(e) => {
                        e.stopPropagation();
                        setAiActiveLesson(lesson);
                        setShowAiStory(true);
                      }}
                      title="Read lesson as an illustrated story"
                    >
                      📖 Story Mode
                    </button>

                    <button
                      className="btn btn-outline"
                      style={{ padding: '3px 10px', fontSize: '0.74rem', color: '#10b981', borderColor: 'rgba(16, 185, 129, 0.4)' }}
                      onClick={(e) => {
                        e.stopPropagation();
                        setAiActiveLesson(lesson);
                        setShowAiReader(true);
                      }}
                      title="Read aloud with text highlighting"
                    >
                      🔊 Read Aloud
                    </button>
                  </div>
                </div>

                <div style={{ textAlign: 'right' }}>
                  <div style={{ fontSize: '1.2rem' }}>{icon}</div>
                  <div style={{ fontSize: '0.75rem', color: 'var(--accent)', fontWeight: 600, marginTop: 2 }}>{gameLabel}</div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Feature 1: AI Doubt Assistant Modal */}
      {showAiChat && aiActiveLesson && (
        <AIDoubtAssistantModal
          lesson={aiActiveLesson}
          isOpen={showAiChat}
          onClose={() => {
            setShowAiChat(false);
            setAiActiveLesson(null);
          }}
        />
      )}

      {/* Feature 4: AI Story Mode Modal */}
      {showAiStory && aiActiveLesson && (
        <AIStoryModal
          lesson={aiActiveLesson}
          isOpen={showAiStory}
          onClose={() => {
            setShowAiStory(false);
            setAiActiveLesson(null);
          }}
        />
      )}

      {/* Feature 5: AI Reading Assistant Modal / Bar */}
      {showAiReader && aiActiveLesson && (
        <AIReadingAssistantBar
          lesson={aiActiveLesson}
          isOpen={showAiReader}
          onClose={() => {
            setShowAiReader(false);
            setAiActiveLesson(null);
          }}
        />
      )}
    </div>
  );
};

export default Lessons;
