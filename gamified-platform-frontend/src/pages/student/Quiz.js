import { useState, useEffect } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import { getQuiz, submitQuiz, getProgress } from '../../services/studentService';
import { offlineStorage } from '../../utils/offlineStorage';
import { syncEngine } from '../../utils/syncEngine';
import { audioEngine } from '../../utils/audioEngine';
import BalloonPop      from './games/BalloonPop';
import TreasureHunt    from './games/TreasureHunt';
import WordBuilder     from './games/WordBuilder';
import MemoryMatch     from './games/MemoryMatch';
import PuzzleChallenge from './games/PuzzleChallenge';
import './games/Games.css';

const GAME_MAP = {
  BALLOON_POP:      BalloonPop,
  TREASURE_HUNT:    TreasureHunt,
  WORD_BUILDER:     WordBuilder,
  MEMORY_MATCH:     MemoryMatch,
  PUZZLE_CHALLENGE: PuzzleChallenge,
};

const Quiz = () => {
  const { lessonId } = useParams();
  const { state }    = useLocation();
  const navigate     = useNavigate();

  const [questions, setQuestions]     = useState([]);
  const [prevProgress, setPrevProgress] = useState(null);
  const [loading, setLoading]         = useState(true);
  const [loadError, setLoadError]     = useState('');
  const [submitting, setSubmitting]   = useState(false);
  const [submitError, setSubmitError] = useState('');
  const [offlineNotice, setOfflineNotice] = useState(false);
  const [xpGained, setXpGained]       = useState(0);
  const [coinsGained, setCoinsGained] = useState(0);

  const [detectedGameType, setDetectedGameType] = useState(state?.gameType || 'BALLOON_POP');

  useEffect(() => {
    Promise.all([getQuiz(lessonId), getProgress()])
      .then(([quizRes, progressRes]) => {
        const qList = quizRes.data.data || [];
        setQuestions(qList);
        const prev = (progressRes.data.data || []).find(
          p => String(p.lesson?.lessonId) === String(lessonId)
        );
        setPrevProgress(prev || null);
      })
      .catch(async () => {
        // Offline Fallback: load questions from local IndexedDB bundle
        try {
          const offlineBundle = await offlineStorage.getDownloadedLesson(lessonId);
          if (offlineBundle && offlineBundle.quizzes && offlineBundle.quizzes.length > 0) {
            setQuestions(offlineBundle.quizzes);
            if (offlineBundle.gameType) {
              setDetectedGameType(offlineBundle.gameType);
            }
            setOfflineNotice(true);
          } else {
            setLoadError('No offline copy found for this lesson. Please connect to internet to download it first.');
          }
        } catch (err) {
          setLoadError('Failed to load game. Please check your connection.');
        }
      })
      .finally(() => setLoading(false));
  }, [lessonId]);

  const handleFinish = async (correctAnswers, xpEarned, coinsEarned) => {
    const prevXp    = prevProgress?.xpAwarded    ?? 0;
    const prevCoins = prevProgress?.coinsAwarded ?? 0;
    setXpGained(Math.max(0, xpEarned - prevXp));
    setCoinsGained(Math.max(0, coinsEarned - prevCoins));
    setSubmitting(true);
    setSubmitError('');

    const calculatedScore = questions.length > 0 ? Math.round((correctAnswers / questions.length) * 100) : 0;

    const payload = {
      lessonId:       Number(lessonId),
      score:          calculatedScore,
      xpEarned,
      coinsEarned,
      totalQuestions: questions.length,
      correctAnswers,
      timeSpentSeconds: 90,
      completedAtIso: new Date().toISOString()
    };

    if (navigator.onLine) {
      try {
        await submitQuiz(payload);
        audioEngine.playLevelUp();
      } catch (e) {
        // Fallback to sync queue
        await syncEngine.queueProgress(payload);
        setSubmitError('Offline: Progress saved locally. Will auto-sync when online.');
        audioEngine.playCoin();
      } finally {
        setSubmitting(false);
      }
    } else {
      // Offline mode: Enqueue to IndexedDB
      await syncEngine.queueProgress(payload);
      setSubmitError('Offline mode: Results saved locally! Will sync automatically once connected.');
      audioEngine.playCoin();
      setSubmitting(false);
    }
  };

  const GameComponent = GAME_MAP[detectedGameType] || BalloonPop;

  if (loading) return <div className="loading">Loading game...</div>;

  if (loadError) return (
    <div className="page">
      <div className="card" style={{ textAlign: 'center', padding: 40 }}>
        <p style={{ color: 'var(--rose)', marginBottom: 16 }}>{loadError}</p>
        <button className="btn btn-outline" onClick={() => navigate(-1)}>Go Back</button>
      </div>
    </div>
  );

  if (questions.length === 0) return (
    <div className="page">
      <div className="card" style={{ textAlign: 'center', padding: 40 }}>
        <p style={{ color: 'var(--text-muted)', marginBottom: 16 }}>
          No questions available for this lesson yet.
        </p>
        <button className="btn btn-outline" onClick={() => navigate(-1)}>Go Back</button>
      </div>
    </div>
  );

  return (
    <div className="page">
      {offlineNotice && (
        <div style={{
          background: 'rgba(245, 158, 11, 0.15)', border: '1px solid #f59e0b',
          color: '#f59e0b', padding: '8px 16px', borderRadius: 8,
          marginBottom: 16, fontSize: '0.85rem', fontWeight: 600
        }}>
          ⚡ Playing from Offline Local Storage. Your rewards will sync when online.
        </div>
      )}

      <GameComponent
        questions={questions}
        onFinish={handleFinish}
        prevProgress={prevProgress}
        submitting={submitting}
        submitError={submitError}
        xpGained={xpGained}
        coinsGained={coinsGained}
      />
    </div>
  );
};

export default Quiz;
