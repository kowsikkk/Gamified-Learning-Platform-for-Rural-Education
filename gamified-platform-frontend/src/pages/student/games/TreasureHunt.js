import { useState } from 'react';
import GameResult from './GameResult';

const TreasureHunt = ({
  questions, onFinish, prevProgress, submitting, submitError,
  xpGained, coinsGained, verifiedScore, pendingSync
}) => {
  const [current, setCurrent] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [answers, setAnswers] = useState([]);
  const [flash, setFlash] = useState(null);
  const [done, setDone] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const q = questions[current];
  const options = [q.option1, q.option2, q.option3, q.option4].filter(Boolean);
  const hasAnswerKey = q.correctAnswer !== undefined && q.correctAnswer !== null;

  const handleAnswer = (opt, idx) => {
    if (flash) return;
    const isCorrect = hasAnswerKey ? opt === q.correctAnswer : true;
    const recorded = [...answers.filter(a => a.questionId !== q.quizId), { questionId: q.quizId, selectedAnswer: opt }];

    if (!hasAnswerKey) {
      setAnswers(recorded);
      setFlash({ idx, type: 'correct-flash' });
      setFeedback('recorded');
      setTimeout(() => {
        setFlash(null);
        setFeedback(null);
        if (current + 1 >= questions.length) {
          setDone(true);
          onFinish(0, 0, 0, recorded);
        } else {
          setCurrent(c => c + 1);
        }
      }, 600);
      return;
    }

    setFlash({ idx, type: isCorrect ? 'correct-flash' : 'wrong-flash' });
    setFeedback(isCorrect ? 'correct' : 'wrong');

    setTimeout(() => {
      setFlash(null);
      setFeedback(null);
      if (!isCorrect) {
        // Record wrong attempt on first try only so final answer reflects retry accurately
        return;
      }
      const newCorrect = correct + 1;
      const newXp = xp + (q.xpReward || 10);
      const newCoins = coins + 2;
      setAnswers(recorded);
      setCorrect(newCorrect);
      setXp(newXp);
      setCoins(newCoins);
      if (current + 1 >= questions.length) {
        setDone(true);
        onFinish(newCorrect, newXp, newCoins, recorded);
      } else {
        setCurrent(c => c + 1);
      }
    }, 700);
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

  const checkpoints = questions.map((_, i) => ({
    unlocked: i < current,
    current: i === current,
    locked: i > current,
  }));

  return (
    <div className="game-shell">
      {feedback && (
        <div className={`feedback-toast ${feedback === 'recorded' ? 'correct' : feedback}`}>
          {feedback === 'correct' ? '🗝️ Checkpoint Unlocked!' : feedback === 'wrong' ? '❌ Wrong Path!' : '🗺️ Clue Recorded!'}
        </div>
      )}

      <div className="game-header">
        <div>
          <div className="game-title">🗺️ Treasure Hunt</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Checkpoint {current + 1} of {questions.length}
          </div>
        </div>
        <div style={{ display: 'flex', gap: 14 }}>
          <div className="game-stat" style={{ color: 'var(--accent)' }}>
            {hasAnswerKey ? `⚡ ${xp} XP` : `📝 ${answers.length}/${questions.length}`}
          </div>
        </div>
      </div>

      <div className="game-progress-wrap">
        <div className="game-progress-fill" style={{ width: `${(current / questions.length) * 100}%` }} />
      </div>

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
          <button type="button" key={i}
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
