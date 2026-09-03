import { useState } from 'react';
import GameResult from './GameResult';

const TreasureHunt = ({ questions, onFinish, prevProgress, submitting, submitError, xpGained, coinsGained }) => {
  const [current, setCurrent] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [flash, setFlash] = useState(null); // { idx, type }
  const [done, setDone] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const q = questions[current];
  const options = [q.option1, q.option2, q.option3, q.option4].filter(Boolean);

  const handleAnswer = (opt, idx) => {
    if (flash) return;
    const isCorrect = opt === q.correctAnswer;
    const newCorrect = correct + (isCorrect ? 1 : 0);
    const newXp      = xp + (isCorrect ? (q.xpReward || 20) : 0);
    const newCoins   = coins + (isCorrect ? 5 : 0);
    setFlash({ idx, type: isCorrect ? 'correct-flash' : 'wrong-flash' });
    setFeedback(isCorrect ? 'correct' : 'wrong');

    setTimeout(() => {
      setFlash(null);
      setFeedback(null);
      if (!isCorrect) return; // wrong answer — stay on same checkpoint, let student retry
      setCorrect(newCorrect);
      setXp(newXp);
      setCoins(newCoins);
      if (current + 1 >= questions.length) {
        setDone(true);
        onFinish(newCorrect, newXp, newCoins);
      } else {
        setCurrent(c => c + 1);
      }
    }, 900);
  };

  if (done) return (
    <GameResult correct={correct} total={questions.length}
      xpGained={xpGained} coinsGained={coinsGained}
      prevProgress={prevProgress} submitting={submitting} submitError={submitError} />
  );

  const checkpoints = questions.map((_, i) => ({
    unlocked: i < current,
    current: i === current,
    locked: i > current,
  }));

  return (
    <div className="game-shell">
      {feedback && <div className={`feedback-toast ${feedback}`}>{feedback === 'correct' ? '🗝️ Checkpoint Unlocked!' : '❌ Wrong Path!'}</div>}

      <div className="game-header">
        <div>
          <div className="game-title">🗺️ Treasure Hunt</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Checkpoint {current + 1} of {questions.length}
          </div>
        </div>
        <div style={{ display: 'flex', gap: 14 }}>
          <div className="game-stat" style={{ color: 'var(--accent)' }}>⚡ {xp} XP</div>
          <div className="game-stat" style={{ color: 'var(--amber)' }}>🪙 {coins}</div>
        </div>
      </div>

      <div className="game-progress-wrap">
        <div className="game-progress-fill" style={{ width: `${(current / questions.length) * 100}%` }} />
      </div>

      {/* Path */}
      <div className="treasure-path">
        {checkpoints.map((cp, i) => (
          <div key={i} className={`checkpoint ${cp.unlocked ? 'unlocked' : cp.current ? 'current' : 'locked'}`}>
            <div className="checkpoint-icon">
              {cp.unlocked ? '✅' : cp.current ? '⭐' : i === questions.length - 1 ? '💰' : '🔒'}
            </div>
            <div>
              <div className="checkpoint-label">
                {i === questions.length - 1 ? 'Treasure Chest' : `Checkpoint ${i + 1}`}
              </div>
              <div className="checkpoint-sub">
                {cp.unlocked ? 'Unlocked' : cp.current ? 'Answer to unlock' : 'Locked'}
              </div>
            </div>
          </div>
        ))}
      </div>

      <div className="game-question">{q.question}</div>

      <div className="treasure-options">
        {options.map((opt, i) => (
          <button key={i}
            className={`treasure-opt ${flash?.idx === i ? flash.type : ''}`}
            onClick={() => handleAnswer(opt, i)}>
            {opt}
          </button>
        ))}
      </div>
    </div>
  );
};

export default TreasureHunt;
