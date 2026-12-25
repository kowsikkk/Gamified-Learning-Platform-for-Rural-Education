import React, { useState, useEffect, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { getStudentRecommendations } from '../services/aiService';
import { offlineStorage } from '../utils/offlineStorage';
import { computeOfflineRecommendations } from '../utils/offlineRecommendationEngine';
import { audioEngine } from '../utils/audioEngine';
import './RecommendationsWidget.css';

const TYPE_CONFIG = {
  NEXT_LESSON: {
    icon: '🚀',
    badge: 'Next Lesson',
    color: '#3b82f6',
    bg: 'rgba(59, 130, 246, 0.12)'
  },
  PRACTICE_AGAIN: {
    icon: '🎯',
    badge: 'Practice Again',
    color: '#f59e0b',
    bg: 'rgba(245, 158, 11, 0.12)'
  },
  SUGGESTED_GAME: {
    icon: '🎮',
    badge: 'Suggested Game',
    color: '#10b981',
    bg: 'rgba(16, 185, 129, 0.12)'
  },
  SUGGESTED_SUBJECT: {
    icon: '📚',
    badge: 'Explore Subject',
    color: '#8b5cf6',
    bg: 'rgba(139, 92, 246, 0.12)'
  },
  REVISION_LESSON: {
    icon: '🔄',
    badge: 'Revision',
    color: '#ec4899',
    bg: 'rgba(236, 72, 153, 0.12)'
  }
};

const RecommendationsWidget = () => {
  const [recommendations, setRecommendations] = useState([]);
  const [weakChapters, setWeakChapters] = useState([]);
  const [mode, setMode] = useState(navigator.onLine ? 'SERVER' : 'OFFLINE_LOCAL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const loadOfflineRecommendations = useCallback(async (reasonMessage = '') => {
    try {
      const [courses, downloadedLessons, progressList, syncQueue, cachedProfile, cachedServerRecs] = await Promise.all([
        offlineStorage.getCachedCourses(),
        offlineStorage.getDownloadedLessons(),
        offlineStorage.getCachedProgress(),
        offlineStorage.getSyncQueue(),
        offlineStorage.getCachedProfile(localStorage.getItem('userEmail') || ''),
        offlineStorage.getCachedRecommendations()
      ]);

      const localResult = computeOfflineRecommendations({
        courses,
        downloadedLessons,
        progressList,
        syncQueue,
        profile: cachedProfile
      });

      if (localResult.recommendations.length > 0) {
        setRecommendations(localResult.recommendations);
        setWeakChapters(localResult.weakChapters);
        setMode('OFFLINE_LOCAL');
        setError('');
      } else if (cachedServerRecs.length > 0) {
        setRecommendations(cachedServerRecs.map(r => ({ ...r, source: 'OFFLINE_CACHED' })));
        setWeakChapters(cachedServerRecs.filter(r => r.recommendationType === 'PRACTICE_AGAIN'));
        setMode('OFFLINE_CACHED');
        setError('');
      } else {
        setRecommendations([]);
        setWeakChapters([]);
        setMode('OFFLINE_LOCAL');
        if (reasonMessage) setError(reasonMessage);
      }
    } catch (offlineErr) {
      setRecommendations([]);
      setError('Unable to compute offline recommendations from local storage.');
    }
  }, []);

  const fetchRecommendations = useCallback(async () => {
    setLoading(true);
    setError('');

    if (!navigator.onLine) {
      await loadOfflineRecommendations();
      setLoading(false);
      return;
    }

    try {
      const res = await getStudentRecommendations();
      const items = res.data?.data || [];
      setRecommendations(items);
      setWeakChapters(
        items
          .filter(r => r.recommendationType === 'PRACTICE_AGAIN')
          .map(r => ({ lessonId: r.lesson?.lessonId, title: r.lesson?.title || r.title, subject: r.subject }))
      );
      setMode('SERVER');
      offlineStorage.cacheRecommendations(items);
    } catch (err) {
      await loadOfflineRecommendations('Could not reach recommendation service; showing offline recommendations if cached.');
    } finally {
      setLoading(false);
    }
  }, [loadOfflineRecommendations]);

  useEffect(() => {
    fetchRecommendations();

    const refresh = () => fetchRecommendations();
    window.addEventListener('networkstatuschanged', refresh);
    window.addEventListener('synccompleted', refresh);
    window.addEventListener('syncqueuechanged', refresh);

    return () => {
      window.removeEventListener('networkstatuschanged', refresh);
      window.removeEventListener('synccompleted', refresh);
      window.removeEventListener('syncqueuechanged', refresh);
    };
  }, [fetchRecommendations]);

  if (loading) {
    return (
      <div className="card rec-container">
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, color: 'var(--text-muted)' }}>
          <span>✨ Analyzing learning patterns &amp; computing weighted recommendations...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="card rec-container">
      <div className="rec-header">
        <div className="rec-header-top">
          <div className="rec-title-wrap">
            <span className="rec-sparkle">✨</span>
            <h3 className="rec-title">Recommended For You</h3>
            <span className="rec-ai-tag">Hybrid AI Engine</span>
            <span className={`rec-mode-pill ${mode === 'SERVER' ? 'mode-online' : 'mode-offline'}`}>
              {mode === 'SERVER' ? '🌐 Online Hybrid (CF + Weighted)' : mode === 'OFFLINE_CACHED' ? '💾 Offline Cached' : '📴 Offline Local Rules'}
            </span>
          </div>
          <button
            type="button"
            className="rec-refresh-btn"
            onClick={fetchRecommendations}
            title="Refresh recommendations"
          >
            ↻ Refresh
          </button>
        </div>
        <span className="rec-subtitle">
          {mode === 'SERVER'
            ? 'Personalized using weighted scoring (6 factors), collaborative filtering, and cold-start rules'
            : 'Generated locally from your IndexedDB courses, downloaded lessons, and queued activity'}
        </span>

        {weakChapters.length > 0 && (
          <div className="rec-weak-strip">
            <span className="rec-weak-label">⚠️ Focus Chapters:</span>
            {weakChapters.map((wc, i) => (
              <span key={wc.lessonId || i} className="rec-weak-chip">
                {wc.title}{wc.bestScore !== undefined ? ` (${wc.bestScore}%)` : ''}
              </span>
            ))}
          </div>
        )}
      </div>

      {error && (
        <div className="rec-error-box" role="alert">
          <span>⚠️ {error}</span>
        </div>
      )}

      {recommendations.length === 0 ? (
        <div className="rec-empty-state">
          <p>
            {navigator.onLine
              ? 'Complete a lesson quiz or browse Courses to generate personalized recommendations!'
              : 'No offline course or lesson cache found yet. Download a lesson while online to unlock offline recommendations.'}
          </p>
          <button
            type="button"
            className="btn btn-outline"
            style={{ fontSize: '0.82rem', marginTop: 8 }}
            onClick={() => navigate('/student/courses')}
          >
            📚 Browse Courses
          </button>
        </div>
      ) : (
        <div className="rec-grid">
          {recommendations.map((rec, idx) => {
            const cfg = TYPE_CONFIG[rec.recommendationType] || TYPE_CONFIG.NEXT_LESSON;
            const lessonId = rec.lesson?.lessonId;
            const gameType = rec.lesson?.gameType || rec.suggestedGame || 'BALLOON_POP';
            const displayScore = rec.score !== undefined && rec.score !== null ? Math.round(rec.score) : rec.priority;

            return (
              <div
                key={rec.id || `${rec.recommendationType}-${lessonId || idx}`}
                className="rec-card"
                onClick={() => {
                  audioEngine.playClick();
                  if (lessonId) {
                    navigate(`/student/quiz/${lessonId}`, {
                      state: { lessonName: rec.lesson?.title || rec.title, gameType }
                    });
                  } else {
                    navigate('/student/courses');
                  }
                }}
              >
                <div className="rec-card-top">
                  <span
                    className="rec-badge"
                    style={{ color: cfg.color, background: cfg.bg, borderColor: cfg.color }}
                  >
                    {cfg.icon} {cfg.badge}
                  </span>
                  {rec.subject && <span className="rec-subject">{rec.subject}</span>}
                </div>

                <h4 className="rec-item-title">{rec.title || rec.lesson?.title}</h4>
                {rec.description && <p className="rec-desc">{rec.description}</p>}
                <p className="rec-reason">{rec.reason}</p>

                <div className="rec-action-row">
                  <span className="rec-game-hint">
                    🎮 {rec.suggestedGame ? rec.suggestedGame.replace(/_/g, ' ') : 'Interactive Game'}
                    {displayScore ? ` • Score ${displayScore}` : ''}
                    {rec.recommendationSource === 'HYBRID_CF_WEIGHTED' ? ' • CF+W' : rec.recommendationSource === 'RULE_BASED_COLD_START' ? ' • Starter' : ''}
                  </span>
                  <span className="rec-start-btn">Start →</span>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default RecommendationsWidget;
