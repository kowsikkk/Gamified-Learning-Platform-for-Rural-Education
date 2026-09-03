import { useState } from 'react';
import GameResult from './GameResult';

const COLORS = ['#e74c3c', '#3498db', '#2ecc71', '#f39c12'];

const BalloonPop = ({ questions, onFinish, prevProgress, submitting, submitError, xpGained, coinsGained }) => {
  const [current, setCurrent] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [popped, setPopped] = useState(null);
  const [done, setDone] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const q = questions[current];
  const options = [q.option1, q.option2, q.option3, q.option4].filter(Boolean);

  const handlePop = (opt, idx) => {
    if (popped !== null) return;
    setPopped(idx);
    const isCorrect = opt === q.correctAnswer;
    const newCorrect = correct + (isCorrect ? 1 : 0);
    const newXp      = xp + (isCorrect ? (q.xpReward || 20) : 0);
    const newCoins   = coins + (isCorrect ? 5 : 0);
    setCorrect(newCorrect);
    setXp(newXp);
    setCoins(newCoins);
    setFeedback(isCorrect ? 'correct' : 'wrong');

    setTimeout(() => {
      setFeedback(null);
      if (current + 1 >= questions.length) {
        setDone(true);
        onFinish(newCorrect, newXp, newCoins);
      } else {
        setCurrent(c => c + 1);
        setPopped(null);
      }
    }, 1000);
  };

  if (done) return (
    <GameResult correct={correct} total={questions.length}
      xpGained={xpGained} coinsGained={coinsGained}
      prevProgress={prevProgress} submitting={submitting} submitError={submitError} />
  );

  const progress = (current / questions.length) * 100;

  return (
    <div className="game-shell">
      {feedback && <div className={`feedback-toast ${feedback}`}>{feedback === 'correct' ? '🎉 Correct!' : '💥 Wrong!'}</div>}

      <div className="game-header">
        <div>
          <div className="game-title">🎈 Balloon Pop</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Question {current + 1} of {questions.length}
          </div>
        </div>
        <div style={{ display: 'flex', gap: 14 }}>
          <div className="game-stat" style={{ color: 'var(--accent)' }}>⚡ {xp} XP</div>
          <div className="game-stat" style={{ color: 'var(--amber)' }}>🪙 {coins}</div>
        </div>
      </div>

      <div className="game-progress-wrap">
        <div className="game-progress-fill" style={{ width: `${progress}%` }} />
      </div>

      <div className="game-question">{q.question}</div>

      <div className="balloon-arena">
        {options.map((opt, i) => (
          <div key={i} className={`balloon-wrap ${popped === i ? 'balloon-pop' : ''}`}
            onClick={() => handlePop(opt, i)}>
            <div className="balloon-body" style={{ background: COLORS[i], color: '#fff' }}>
              {opt}
            </div>
            <div className="balloon-string" />
          </div>
        ))}
      </div>

      <div style={{ textAlign: 'center', color: 'var(--text-muted)', fontSize: '0.85rem' }}>
        🎈 Pop the balloon with the correct answer!
      </div>
    </div>
  );
};

export default BalloonPop;
