import { useState, useEffect } from 'react';
import GameResult from './GameResult';

const shuffle = (arr) => [...arr].sort(() => Math.random() - 0.5);

const WordBuilder = ({ questions, onFinish, prevProgress, submitting, submitError, xpGained, coinsGained }) => {
  const [current, setCurrent] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [done, setDone] = useState(false);
  const [feedback, setFeedback] = useState(null);

  // For current question: the target word is correctAnswer
  const q = questions[current];
  const target = q.correctAnswer.toUpperCase();
  const [letters, setLetters] = useState(() => shuffle(target.split('').map((l, i) => ({ l, id: i, used: false }))));
  const [built, setBuilt] = useState([]); // array of { l, id }

  useEffect(() => {
    const t = questions[current].correctAnswer.toUpperCase();
    setLetters(shuffle(t.split('').map((l, i) => ({ l, id: i, used: false }))));
    setBuilt([]);
  }, [current, questions]);

  const addLetter = (tile) => {
    if (tile.used) return;
    setLetters(prev => prev.map(t => t.id === tile.id ? { ...t, used: true } : t));
    setBuilt(prev => [...prev, tile]);
  };

  const removeLetter = (idx) => {
    const tile = built[idx];
    setBuilt(prev => prev.filter((_, i) => i !== idx));
    setLetters(prev => prev.map(t => t.id === tile.id ? { ...t, used: false } : t));
  };

  const checkWord = () => {
    const word = built.map(t => t.l).join('');
    const isCorrect = word === target;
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
      }
    }, 1000);
  };

  if (done) return (
    <GameResult correct={correct} total={questions.length}
      xpGained={xpGained} coinsGained={coinsGained}
      prevProgress={prevProgress} submitting={submitting} submitError={submitError} />
  );

  return (
    <div className="game-shell">
      {feedback && <div className={`feedback-toast ${feedback}`}>{feedback === 'correct' ? '🎉 Correct!' : '❌ Try Again!'}</div>}

      <div className="game-header">
        <div>
          <div className="game-title">🔤 Word Builder</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Word {current + 1} of {questions.length}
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

      <div className="game-question">{q.question}</div>

      <div className="word-hint">Build the answer word — tap letters to add, tap slots to remove</div>

      {/* Answer slots */}
      <div className="word-target">
        {Array.from({ length: target.length }).map((_, i) => (
          <div key={i} className={`letter-slot ${built[i] ? 'filled' : ''}`}
            onClick={() => built[i] && removeLetter(i)}>
            {built[i]?.l || ''}
          </div>
        ))}
      </div>

      {/* Letter bank */}
      <div className="letter-bank">
        {letters.map((tile) => (
          <div key={tile.id} className={`letter-tile ${tile.used ? 'used' : ''}`}
            onClick={() => addLetter(tile)}>
            {tile.l}
          </div>
        ))}
      </div>

      <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
        <button className="btn btn-outline" onClick={() => {
          const t = target;
          setLetters(shuffle(t.split('').map((l, i) => ({ l, id: i, used: false }))));
          setBuilt([]);
        }}>Reset</button>
        <button className="btn btn-primary" onClick={checkWord} disabled={built.length !== target.length}>
          Check Word ✓
        </button>
      </div>
    </div>
  );
};

export default WordBuilder;
