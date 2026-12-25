import { useState, useEffect, useMemo } from 'react';
import GameResult from './GameResult';

const shuffle = (arr) => [...arr].sort(() => Math.random() - 0.5);

const MemoryMatch = ({
  questions, onFinish, prevProgress, submitting, submitError,
  xpGained, coinsGained, verifiedScore, pendingSync
}) => {
  const [cards, setCards] = useState([]);
  const [flipped, setFlipped] = useState([]);
  const [matched, setMatched] = useState([]);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [done, setDone] = useState(false);
  const [locked, setLocked] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const usedQs = useMemo(() => questions.slice(0, 6), [questions]);

  useEffect(() => {
    const pairs = usedQs.flatMap((q, i) => [
      { id: `q${i}`, pairId: i, type: 'question', text: q.question.length > 40 ? q.question.slice(0, 40) + '…' : q.question },
      { id: `a${i}`, pairId: i, type: 'answer',   text: q.correctAnswer },
    ]);
    setCards(shuffle(pairs));
    setFlipped([]);
    setMatched([]);
    setCorrect(0);
    setXp(0);
    setCoins(0);
    setDone(false);
  }, [usedQs]);

  const handleFlip = (card) => {
    if (locked || flipped.length === 2 || flipped.find(c => c.id === card.id) || matched.includes(card.pairId)) return;
    const newFlipped = [...flipped, card];
    setFlipped(newFlipped);

    if (newFlipped.length === 2) {
      setLocked(true);
      const [a, b] = newFlipped;
      if (a.pairId === b.pairId && a.type !== b.type) {
        const newMatched = [...matched, a.pairId];
        const newCorrect = correct + 1;
        const newXp      = xp + (usedQs[a.pairId]?.xpReward || 10);
        const newCoins   = coins + 2;
        setCorrect(newCorrect);
        setXp(newXp);
        setCoins(newCoins);
        setFeedback('correct');
        setTimeout(() => {
          setMatched(newMatched);
          setFlipped([]);
          setLocked(false);
          setFeedback(null);
          if (newMatched.length === usedQs.length) {
            setDone(true);
            const submittedAnswers = usedQs.map(q => ({ questionId: q.quizId, selectedAnswer: q.correctAnswer }));
            onFinish(newCorrect, newXp, newCoins, submittedAnswers);
          }
        }, 650);
      } else {
        setFeedback('wrong');
        setTimeout(() => {
          setFlipped([]);
          setLocked(false);
          setFeedback(null);
        }, 800);
      }
    }
  };

  if (done) {
    const finalCorrect = verifiedScore !== null
      ? Math.round((verifiedScore / 100) * usedQs.length)
      : correct;
    return (
      <GameResult
        correct={finalCorrect}
        total={usedQs.length}
        xpGained={xpGained}
        coinsGained={coinsGained}
        prevProgress={prevProgress}
        submitting={submitting}
        submitError={submitError}
        questions={usedQs}
        pendingSync={pendingSync}
      />
    );
  }

  return (
    <div className="game-shell">
      {feedback && <div className={`feedback-toast ${feedback}`}>{feedback === 'correct' ? '🎉 Match!' : '❌ No Match'}</div>}

      <div className="game-header">
        <div>
          <div className="game-title">🃏 Memory Match</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Match questions with answers
          </div>
        </div>
        <div style={{ display: 'flex', gap: 14 }}>
          <div className="game-stat" style={{ color: 'var(--green)' }}>✅ {matched.length}/{usedQs.length}</div>
          <div className="game-stat" style={{ color: 'var(--amber)' }}>🪙 {coins}</div>
        </div>
      </div>

      <div style={{ textAlign: 'center', fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: 14 }}>
        Flip cards to match each question with its correct answer
      </div>

      <div className="memory-grid">
        {cards.map(card => {
          const isFlipped = flipped.find(c => c.id === card.id);
          const isMatched = matched.includes(card.pairId);
          return (
            <div key={card.id}
              role="button"
              tabIndex={0}
              onKeyDown={(e) => (e.key === 'Enter' || e.key === ' ') && handleFlip(card)}
              className={`memory-card ${isFlipped || isMatched ? 'flipped' : ''} ${isMatched ? 'matched' : ''}`}
              onClick={() => handleFlip(card)}>
              <div className="memory-card-inner">
                <div className="memory-front">🎴</div>
                <div className="memory-back">
                  <span style={{ fontSize: card.type === 'question' ? '0.72rem' : '0.88rem' }}>
                    {card.type === 'question' ? '❓ ' : '✅ '}{card.text}
                  </span>
                </div>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default MemoryMatch;
