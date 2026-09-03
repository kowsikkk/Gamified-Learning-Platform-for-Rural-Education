import { useState } from 'react';
import { useNavigate, useParams, useLocation } from 'react-router-dom';
import AIDoubtAssistantModal from '../../../components/AIDoubtAssistantModal';

const GameResult = ({ correct, total, xpGained, coinsGained, prevProgress, submitting, submitError, questions = [] }) => {
  const navigate = useNavigate();
  const { lessonId } = useParams();
  const { state } = useLocation();
  const [showAiChat, setShowAiChat] = useState(false);

  const pct = total > 0 ? Math.round((correct / total) * 100) : 0;
  const bestScore = prevProgress ? Math.max(prevProgress.bestScore ?? prevProgress.score ?? 0, pct) : pct;
  const isRetake = prevProgress !== null;

  const grade = pct >= 80 ? { emoji: '🏆', label: 'Excellent!',  color: 'var(--green)' }
              : pct >= 50 ? { emoji: '⭐', label: 'Good Job!',   color: 'var(--amber)' }
              :             { emoji: '💪', label: 'Keep Trying!', color: 'var(--rose)'  };

  const lessonObj = {
    lessonId: Number(lessonId || 1),
    title: state?.lessonName || 'Current Game Challenge',
    gameType: state?.gameType || 'BALLOON_POP',
    description: `Student completed ${correct}/${total} correct in game.`
  };

  return (
    <div className="game-result">
      <div className="result-emoji">{grade.emoji}</div>
      <div className="result-title" style={{ color: grade.color }}>{grade.label}</div>
      <div className="result-score" style={{ color: grade.color }}>{pct}%</div>
      <div style={{ color: 'var(--text-muted)', fontSize: '0.9rem', marginBottom: 16 }}>
        {correct} / {total} correct
        {isRetake && <span style={{ marginLeft: 12, color: 'var(--accent)' }}>Best: {bestScore}%</span>}
      </div>

      {submitting && <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem', marginBottom: 12 }}>Saving results...</p>}
      {!submitting && !submitError && <p style={{ color: 'var(--green)', fontSize: '0.85rem', marginBottom: 12 }}>✓ Results saved</p>}
      {submitError && <div className="alert alert-error" style={{ marginBottom: 12 }}>{submitError}</div>}

      <div className="result-rewards">
        <div className="reward-chip" style={{ background: 'var(--accent-dim)', border: '1px solid var(--accent)', color: 'var(--accent)' }}>
          ⚡ +{xpGained} XP
        </div>
        <div className="reward-chip" style={{ background: 'var(--amber-dim)', border: '1px solid var(--amber)', color: 'var(--amber)' }}>
          🪙 +{coinsGained} Coins
        </div>
      </div>

      {isRetake && xpGained === 0 && (
        <p style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginBottom: 16 }}>
          Beat your best score to earn more XP!
        </p>
      )}

      {/* Feature 1: Ask AI Doubt Assistant Action */}
      <div style={{ margin: '14px 0' }}>
        <button
          className="btn btn-outline"
          style={{
            borderColor: '#38bdf8',
            color: '#38bdf8',
            background: 'rgba(56, 189, 248, 0.1)',
            padding: '8px 18px',
            fontSize: '0.9rem',
            fontWeight: 700,
            display: 'inline-flex',
            alignItems: 'center',
            gap: 8
          }}
          onClick={() => setShowAiChat(true)}
        >
          🤖 Ask AI (Clear Your Doubts)
        </button>
      </div>

      <div style={{ display: 'flex', gap: 12, justifyContent: 'center', flexWrap: 'wrap', marginTop: 8 }}>
        <button className="btn btn-outline" onClick={() => navigate(-1)}>Back to Lessons</button>
        <button className="btn btn-primary" onClick={() => navigate('/student/dashboard', { state: { refresh: true } })}>
          View Dashboard
        </button>
      </div>

      {/* AI Doubt Assistant Modal */}
      {showAiChat && (
        <AIDoubtAssistantModal
          lesson={lessonObj}
          currentQuestions={questions}
          isOpen={showAiChat}
          onClose={() => setShowAiChat(false)}
        />
      )}
    </div>
  );
};

export default GameResult;
