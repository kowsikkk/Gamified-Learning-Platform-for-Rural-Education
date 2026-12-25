import { useState, useEffect, useMemo } from 'react';
import GameResult from './GameResult';

const shuffle = (arr) => [...arr].sort(() => Math.random() - 0.5);

// Unicode/Tamil grapheme-safe splitter so combining vowel signs stay attached to base letters
const splitGraphemes = (text) => {
  const normalized = (text || '').trim();
  if (!normalized) return [];
  if (typeof Intl !== 'undefined' && Intl.Segmenter) {
    const seg = new Intl.Segmenter(undefined, { granularity: 'grapheme' });
    return Array.from(seg.segment(normalized), s => s.segment);
  }
  return Array.from(normalized);
};

const isAsciiOnly = (str) => /^[ -~]*$/.test(str || '');

const WordBuilder = ({
  questions, onFinish, prevProgress, submitting, submitError,
  xpGained, coinsGained, verifiedScore, pendingSync
}) => {
  const [current, setCurrent] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [answers, setAnswers] = useState([]);
  const [done, setDone] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const q = questions[current];
  const rawAnswer = (q.correctAnswer || '').trim();
  const target = useMemo(
    () => (isAsciiOnly(rawAnswer) ? rawAnswer.toUpperCase() : rawAnswer),
    [rawAnswer]
  );
  const targetGraphemes = useMemo(() => splitGraphemes(target), [target]);

  const [letters, setLetters] = useState(() =>
    shuffle(targetGraphemes.map((l, i) => ({ l, id: i, used: false })))
  );
  const [built, setBuilt] = useState([]);

  useEffect(() => {
    setLetters(shuffle(targetGraphemes.map((l, i) => ({ l, id: i, used: false }))));
    setBuilt([]);
  }, [current, targetGraphemes]);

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
    const updatedAnswers = [...answers, { questionId: q.quizId, selectedAnswer: word }];
    const newCorrect = correct + (isCorrect ? 1 : 0);
    const newXp      = xp + (isCorrect ? (q.xpReward || 10) : 0);
    const newCoins   = coins + (isCorrect ? 2 : 0);
    setAnswers(updatedAnswers);
    setCorrect(newCorrect);
    setXp(newXp);
    setCoins(newCoins);
    setFeedback(isCorrect ? 'correct' : 'wrong');

    setTimeout(() => {
      setFeedback(null);
      if (current + 1 >= questions.length) {
        setDone(true);
        onFinish(newCorrect, newXp, newCoins, updatedAnswers);
      } else {
        setCurrent(c => c + 1);
      }
    }, 800);
  };

  if (done) {
    const finalCorrect = verifiedScore !== null
      ? Math.round((verifiedScore / 100) * questions.length)
      : correct;
    return (
      <GameResult
        correct={finalCorrect}
        total={questions.length}
        xpGained={xpGained}
        coinsGained={coinsGained}
        prevProgress={prevProgress}
        submitting={submitting}
        submitError={submitError}
        questions={questions}
        pendingSync={pendingSync}
      />
    );
  }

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

      <div className="word-target">
        {Array.from({ length: targetGraphemes.length }).map((_, i) => (
          <button
            type="button"
            key={i}
            className={`letter-slot ${built[i] ? 'filled' : ''}`}
            onClick={() => built[i] && removeLetter(i)}
          >
            {built[i]?.l || ''}
          </button>
        ))}
      </div>

      <div className="letter-bank">
        {letters.map((tile) => (
          <button
            type="button"
            key={tile.id}
            className={`letter-tile ${tile.used ? 'used' : ''}`}
            onClick={() => addLetter(tile)}
            disabled={tile.used}
          >
            {tile.l}
          </button>
        ))}
      </div>

      <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
        <button type="button" className="btn btn-outline" onClick={() => {
          setLetters(shuffle(targetGraphemes.map((l, i) => ({ l, id: i, used: false }))));
          setBuilt([]);
        }}>Reset</button>
        <button type="button" className="btn btn-primary" onClick={checkWord} disabled={built.length !== targetGraphemes.length}>
          Check Word ✓
        </button>
      </div>
    </div>
  );
};

export default WordBuilder;
