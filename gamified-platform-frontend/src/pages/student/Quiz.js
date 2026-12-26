import { useState, useEffect, useRef } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import { getQuiz, submitQuiz, getProgress, downloadLesson } from '../../services/studentService';
import { offlineStorage } from '../../utils/offlineStorage';
import { syncEngine } from '../../utils/syncEngine';
import { audioEngine } from '../../utils/audioEngine';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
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

const GAMES_REQUIRING_ANSWER_TEXT = new Set(['WORD_BUILDER', 'MEMORY_MATCH', 'PUZZLE_CHALLENGE']);

const createAttemptId = () => {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return crypto.randomUUID();
  }
  return `att_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
};

const Quiz = () => {
  const { lessonId } = useParams();
  const { state }    = useLocation();
  const navigate     = useNavigate();
  const { isReady, isOnline } = useBackendReadiness();

  const startTimeRef = useRef(Date.now());
  const attemptIdRef = useRef(createAttemptId());
  const submitLockRef = useRef(false);

  const [questions, setQuestions]       = useState([]);
  const [contentVersion, setContentVersion] = useState(null);
  const [prevProgress, setPrevProgress] = useState(null);
  const [loading, setLoading]           = useState(true);
  const [loadError, setLoadError]       = useState('');
  const [submitting, setSubmitting]     = useState(false);
  const [submitError, setSubmitError]   = useState('');
  const [offlineNotice, setOfflineNotice] = useState(false);
  const [xpGained, setXpGained]         = useState(0);
  const [coinsGained, setCoinsGained]   = useState(0);
  const [verifiedScore, setVerifiedScore] = useState(null);
  const [pendingSync, setPendingSync]   = useState(false);

  const [detectedGameType, setDetectedGameType] = useState(state?.gameType || 'BALLOON_POP');

  useEffect(() => {
    startTimeRef.current = Date.now();
    attemptIdRef.current = createAttemptId();
    submitLockRef.current = false;
    setLoading(true);
    setLoadError('');

    const loadOfflineFallback = async () => {
      try {
        const offlineBundle = await offlineStorage.getDownloadedLesson(lessonId);
        if (offlineBundle && offlineBundle.quizzes && offlineBundle.quizzes.length > 0) {
          setQuestions(offlineBundle.quizzes);
          setContentVersion(offlineBundle.contentVersion || null);
          if (offlineBundle.gameType) setDetectedGameType(offlineBundle.gameType);
          setOfflineNotice(true);
        } else {
          setLoadError('No offline copy found for this lesson. Please connect to internet to download it first.');
        }
      } catch {
        setLoadError('Failed to load game. Please check your connection.');
      }
    };

    if (!isOnline || !isReady) {
      loadOfflineFallback().finally(() => setLoading(false));
      return;
    }

    const loadOnline = async () => {
      const requestedType = state?.gameType || 'BALLOON_POP';
      if (GAMES_REQUIRING_ANSWER_TEXT.has(requestedType)) {
        const [bundleRes, progressRes] = await Promise.all([downloadLesson(lessonId), getProgress()]);
        const bundle = bundleRes.data?.data;
        setQuestions(bundle?.quizzes || []);
        setContentVersion(bundle?.contentVersion || null);
        if (bundle?.gameType) setDetectedGameType(bundle.gameType);
        setOfflineNotice(false);
        const prev = (progressRes.data.data || []).find(
          p => String(p.lesson?.lessonId) === String(lessonId)
        );
        setPrevProgress(prev || null);
      } else {
        const [quizRes, progressRes] = await Promise.all([getQuiz(lessonId), getProgress()]);
        const qList = quizRes.data?.data || [];
        setQuestions(qList);
        setOfflineNotice(false);
        if (qList.length > 0 && qList[0].contentVersion) {
          setContentVersion(qList[0].contentVersion);
        }
        const prev = (progressRes.data.data || []).find(
          p => String(p.lesson?.lessonId) === String(lessonId)
        );
        setPrevProgress(prev || null);
      }
    };

    loadOnline()
      .catch(loadOfflineFallback)
      .finally(() => setLoading(false));
  }, [lessonId, state?.gameType, isOnline, isReady]);

  const handleFinish = async (localCorrect, localXp, localCoins, submittedAnswers = []) => {
    if (submitLockRef.current) return;
    submitLockRef.current = true;
    const elapsedSeconds = Math.max(1, Math.round((Date.now() - startTimeRef.current) / 1000));
    setSubmitting(true);
    setSubmitError('');

    const normalizedAnswers = submittedAnswers.length > 0
      ? submittedAnswers
      : questions.map(q => ({ questionId: q.quizId, selectedAnswer: '' }));

    const provisionalScore = questions.length > 0 ? Math.round((localCorrect / questions.length) * 100) : 0;

    const payload = {
      attemptId: attemptIdRef.current,
      clientSyncId: attemptIdRef.current,
      lessonId: Number(lessonId),
      contentVersion,
      answers: normalizedAnswers,
      timeSpentSeconds: elapsedSeconds,
      completedAtIso: new Date().toISOString(),
      // Provisional display metadata only; backend always recalculates official score/XP/coins
      score: provisionalScore,
      xpEarned: localXp,
      coinsEarned: localCoins,
      totalQuestions: questions.length,
      correctAnswers: localCorrect
    };

    if (isOnline && isReady && !offlineNotice) {
      try {
        const res = await submitQuiz(payload);
        const result = res.data?.data;
        if (result) {
          setXpGained(result.xpAwarded ?? 0);
          setCoinsGained(result.coinsAwarded ?? 0);
          setVerifiedScore(result.scorePercentage ?? provisionalScore);
          setPendingSync(false);
        }
        await offlineStorage.clearDraftAttempt(lessonId);
        window.dispatchEvent(new Event('profilechanged'));
        audioEngine.playLevelUp();
      } catch (e) {
        // Safe idempotent fallback: same clientSyncId prevents duplicate attempts or double rewards on retry.
        await syncEngine.queueProgress(payload);
        setXpGained(0);
        setCoinsGained(0);
        setPendingSync(true);
        setSubmitError('Saved locally as pending. Official score and rewards will be verified when back online.');
        audioEngine.playCoin();
      } finally {
        setSubmitting(false);
      }
    } else {
      await syncEngine.queueProgress(payload);
      setXpGained(0);
      setCoinsGained(0);
      setPendingSync(true);
      setSubmitError('Offline mode: Attempt saved locally (pending verification). Official rewards will be calculated on sync.');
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
          ⚡ Playing from Offline Local Storage. Official rewards remain pending until verified during sync.
        </div>
      )}

      {state?.recommendedDifficulty && (
        <div style={{
          background: 'rgba(139, 92, 246, 0.12)', border: '1px solid rgba(167, 139, 250, 0.45)',
          color: 'var(--text-primary)', padding: '6px 14px', borderRadius: 8,
          marginBottom: 14, fontSize: '0.82rem', display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 8
        }}>
          <span>🧠 Adaptive Target: <strong>{state.recommendedDifficulty}</strong></span>
          {state.masteryProbability !== undefined && state.masteryProbability !== null && (
            <span style={{ color: '#a78bfa', fontWeight: 600 }}>
              BKT Mastery P(L): {Math.round(state.masteryProbability * 100)}%
            </span>
          )}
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
        verifiedScore={verifiedScore}
        pendingSync={pendingSync}
        isOffline={offlineNotice}
      />
    </div>
  );
};

export default Quiz;
