import { useState } from 'react';
import GameResult from './GameResult';

const MAX_HEARTS = 3;

const MathAdventure = ({ questions, onFinish, prevProgress, submitting, submitError, xpGained, coinsGained }) => {
  const [current, setCurrent] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [hearts, setHearts] = useState(MAX_HEARTS);
  const [flash, setFlash] = useState(null);
  const [done, setDone] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const q = questions[current];
  const options = [q.option1, q.option2, q.option3, q.option4].filter(Boolean);
  const charLeft = questions.length > 1 ? `${(current / (questions.length - 1)) * 88}%` : '0%';

  const handleAnswer = (opt, idx) => {
    if (flash) return;
    const isCorrect = opt === q.correctAnswer;
    const newCorrect = correct + (isCorrect ? 1 : 0);
    const newXp      = xp + (isCorrect ? (q.xpReward || 20) : 0);
    const newCoins   = coins + (isCorrect ? 5 : 0);
    const newHearts  = isCorrect ? hearts : Math.max(0, hearts - 1);
    setCorrect(newCorrect);
    setXp(newXp);
    setCoins(newCoins);
    setHearts(newHearts);
    setFlash({ idx, type: isCorrect ? 'correct-flash' : 'wrong-flash' });
    setFeedback(isCorrect ? 'correct' : 'wrong');

    const gameOver = !isCorrect && newHearts === 0;

    setTimeout(() => {
      setFlash(null);
      setFeedback(null);
      if (gameOver || current + 1 >= questions.length) {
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

  // Stars scattered in scene
  const stars = [
    { left: '10%', top: '20%', delay: '0s' },
    { left: '30%', top: '10%', delay: '0.5s' },
    { left: '55%', top: '25%', delay: '1s' },
    { left: '75%', top: '12%', delay: '0.3s' },
    { left: '90%', top: '22%', delay: '0.8s' },
  ];

  return (
    <div className="game-shell">
      {feedback && <div className={`feedback-toast ${feedback}`}>{feedback === 'correct' ? '🚀 Forward!' : '💔 Wrong!'}</div>}

      <div className="game-header">
        <div>
          <div className="game-title">🧮 Math Adventure</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Question {current + 1} of {questions.length}
          </div>
        </div>
        <div style={{ display: 'flex', gap: 14, alignItems: 'center' }}>
          <div className="hearts">
            {Array.from({ length: MAX_HEARTS }).map((_, i) => (
              <span key={i} className={`heart ${i >= hearts ? 'lost' : ''}`}>❤️</span>
            ))}
          </div>
          <div className="game-stat" style={{ color: 'var(--amber)' }}>🪙 {coins}</div>
        </div>
      </div>

      <div className="game-progress-wrap">
        <div className="game-progress-fill" style={{ width: `${(current / questions.length) * 100}%` }} />
      </div>

      {/* Adventure scene */}
      <div className="adventure-scene">
        {stars.map((s, i) => (
          <div key={i} className="adventure-star" style={{ left: s.left, top: s.top, animationDelay: s.delay }}>⭐</div>
        ))}
        <div className="adventure-path">
          {questions.map((_, i) => (
            <div key={i} className={`path-step ${i < current ? 'done' : ''}`} />
          ))}
        </div>
        <div className="adventure-character" style={{ left: charLeft }}>🧑‍🚀</div>
        <div className="adventure-ground" />
      </div>

      <div className="game-question">{q.question}</div>

      <div className="adventure-options">
        {options.map((opt, i) => (
          <button key={i}
            className={`adventure-opt ${flash?.idx === i ? flash.type : ''}`}
            onClick={() => handleAnswer(opt, i)}>
            {opt}
          </button>
        ))}
      </div>
    </div>
  );
};

export default MathAdventure;
