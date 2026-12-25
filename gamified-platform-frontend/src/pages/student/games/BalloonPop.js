import { useState } from 'react';
import GameResult from './GameResult';

const COLORS = ['#e74c3c', '#3498db', '#2ecc71', '#f39c12'];

const BalloonPop = ({
  questions, onFinish, prevProgress, submitting, submitError,
  xpGained, coinsGained, verifiedScore, pendingSync
}) => {
  const [current, setCurrent] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [answers, setAnswers] = useState([]);
  const [popped, setPopped] = useState(null);
  const [done, setDone] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const q = questions[current];
  const options = [q.option1, q.option2, q.option3, q.option4].filter(Boolean);
  const hasAnswerKey = q.correctAnswer !== undefined && q.correctAnswer !== null;

  const handlePop = (opt, idx) => {
    if (popped !== null) return;
    setPopped(idx);
    const updatedAnswers = [...answers, { questionId: q.quizId, selectedAnswer: opt }];
    setAnswers(updatedAnswers);

    const isCorrect = hasAnswerKey ? opt === q.correctAnswer : false;
    const newCorrect = correct + (isCorrect ? 1 : 0);
    const newXp      = xp + (isCorrect ? (q.xpReward || 10) : 0);
    const newCoins   = coins + (isCorrect ? 2 : 0);
    setCorrect(newCorrect);
    setXp(newXp);
    setCoins(newCoins);
    setFeedback(hasAnswerKey ? (isCorrect ? 'correct' : 'wrong') : 'recorded');

    setTimeout(() => {
      setFeedback(null);
      if (current + 1 >= questions.length) {
        setDone(true);
        onFinish(newCorrect, newXp, newCoins, updatedAnswers);
      } else {
        setCurrent(c => c + 1);
        setPopped(null);
      }
    }, 650);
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

  const progress = (current / questions.length) * 100;

  return (
    <div className="game-shell">
      {feedback && (
        <div className={`feedback-toast ${feedback === 'recorded' ? 'correct' : feedback}`}>
          {feedback === 'correct' ? '🎉 Correct!' : feedback === 'wrong' ? '💥 Wrong!' : '🎈 Answer Recorded!'}
        </div>
      )}

      <div className="game-header">
        <div>
          <div className="game-title">🎈 Balloon Pop</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Question {current + 1} of {questions.length}
          </div>
        </div>
        <div style={{ display: 'flex', gap: 14 }}>
          <div className="game-stat" style={{ color: 'var(--accent)' }}>
            {hasAnswerKey ? `⚡ ${xp} XP` : `📝 ${answers.length}/${questions.length}`}
          </div>
        </div>
      </div>

      <div className="game-progress-wrap">
        <div className="game-progress-fill" style={{ width: `${progress}%` }} />
      </div>

      <div className="game-question">{q.question}</div>

      <div className="balloon-arena">
        {options.map((opt, i) => (
          <button
            type="button"
            key={i}
            className={`balloon-wrap ${popped === i ? 'balloon-pop' : ''}`}
            onClick={() => handlePop(opt, i)}
            style={{ background: 'transparent', border: 'none', cursor: 'pointer' }}
          >
            <div className="balloon-body" style={{ background: COLORS[i % COLORS.length], color: '#fff' }}>
              {opt}
            </div>
            <div className="balloon-string" />
          </button>
        ))}
      </div>

      <div style={{ textAlign: 'center', color: 'var(--text-muted)', fontSize: '0.85rem' }}>
        🎈 {hasAnswerKey ? 'Pop the balloon with the correct answer! (Offline provisional scoring)' : 'Pop a balloon to lock in your answer. Official score is verified on submit.'}
      </div>
    </div>
  );
};

export default BalloonPop;
