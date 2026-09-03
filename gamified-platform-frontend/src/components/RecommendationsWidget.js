import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { getStudentRecommendations } from '../services/aiService';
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
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  useEffect(() => {
    getStudentRecommendations()
      .then(res => {
        setRecommendations(res.data.data || []);
      })
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  if (loading) {
    return (
      <div className="card rec-container">
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, color: 'var(--text-muted)' }}>
          <span>✨ Analyzing learning patterns &amp; computing personalized recommendations...</span>
        </div>
      </div>
    );
  }

  if (recommendations.length === 0) return null;

  return (
    <div className="card rec-container">
      <div className="rec-header">
        <div className="rec-title-wrap">
          <span className="rec-sparkle">✨</span>
          <h3 className="rec-title">Recommended For You</h3>
          <span className="rec-ai-tag">AI Powered</span>
        </div>
        <span className="rec-subtitle">Personalized next steps based on your quiz &amp; game scores</span>
      </div>

      <div className="rec-grid">
        {recommendations.map((rec) => {
          const cfg = TYPE_CONFIG[rec.recommendationType] || TYPE_CONFIG.NEXT_LESSON;
          const lessonId = rec.lesson?.lessonId;
          const gameType = rec.lesson?.gameType || rec.suggestedGame || 'BALLOON_POP';

          return (
            <div
              key={rec.id}
              className="rec-card"
              onClick={() => {
                audioEngine.playClick();
                if (lessonId) {
                  navigate(`/student/quiz/${lessonId}`, {
                    state: { lessonName: rec.lesson?.title, gameType: gameType }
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
              <p className="rec-reason">{rec.reason}</p>

              <div className="rec-action-row">
                <span className="rec-game-hint">
                  🎮 {rec.suggestedGame ? rec.suggestedGame.replace(/_/g, ' ') : 'Interactive Game'}
                </span>
                <span className="rec-start-btn">Start →</span>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default RecommendationsWidget;
