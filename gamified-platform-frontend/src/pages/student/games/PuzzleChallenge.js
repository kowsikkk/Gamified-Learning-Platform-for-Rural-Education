import { useState, useEffect } from 'react';
import GameResult from './GameResult';

const shuffle = (arr) => [...arr].sort(() => Math.random() - 0.5);

const PuzzleChallenge = ({
  questions, onFinish, prevProgress, submitting, submitError,
  xpGained, coinsGained, verifiedScore, pendingSync
}) => {
  const [correct, setCorrect] = useState(0);
  const [xp, setXp] = useState(0);
  const [coins, setCoins] = useState(0);
  const [done, setDone] = useState(false);
  const [shuffledAnswers, setShuffledAnswers] = useState([]);
  const [selectedQ, setSelectedQ] = useState(null);   // index of selected question
  const [matches, setMatches] = useState({});          // { qIdx: answerText }
  const [results, setResults] = useState({});          // { qIdx: 'correct'|'wrong' }
  const [checked, setChecked] = useState(false);
  const [feedback, setFeedback] = useState(null);

  useEffect(() => {
    setShuffledAnswers(shuffle(questions.map((q, i) => ({ id: i, text: q.correctAnswer }))));
    setSelectedQ(null);
    setMatches({});
    setResults({});
    setChecked(false);
    setFeedback(null);
  }, [questions]);

  const handleQuestionClick = (qIdx) => {
    if (checked) return;
    setSelectedQ(selectedQ === qIdx ? null : qIdx);
  };

  const handleAnswerClick = (ans) => {
    if (checked || selectedQ === null) return;

    // If this answer is already matched to another question, unlink it first
    const prevQIdx = Object.keys(matches).find(k => matches[k] === ans.text);
    const newMatches = { ...matches };
    if (prevQIdx !== undefined) delete newMatches[prevQIdx];

    // If selected question already had a match, just replace it
    newMatches[selectedQ] = ans.text;
    setMatches(newMatches);
    setSelectedQ(null);
  };

  const handleCheck = () => {
    if (Object.keys(matches).length !== questions.length) return;
    const newResults = {};
    let newCorrect = 0;
    let newXp = 0;
    let newCoins = 0;
    questions.forEach((q, i) => {
      const isCorrect = matches[i] === q.correctAnswer;
      newResults[i] = isCorrect ? 'correct' : 'wrong';
      if (isCorrect) {
        newCorrect++;
        newXp += q.xpReward || 20;
        newCoins += 5;
      }
    });
    setResults(newResults);
    setCorrect(newCorrect);
    setXp(newXp);
    setCoins(newCoins);
    setChecked(true);
    setFeedback(newCorrect === questions.length ? 'correct' : 'wrong');

    setTimeout(() => {
      setFeedback(null);
      setDone(true);
      const submittedAnswers = questions.map((q, i) => ({
        questionId: q.quizId,
        selectedAnswer: matches[i] || ''
      }));
      onFinish(newCorrect, newXp, newCoins, submittedAnswers);
    }, 1000);
  };

  const handleReset = () => {
    setMatches({});
    setResults({});
    setSelectedQ(null);
    setChecked(false);
    setFeedback(null);
    setShuffledAnswers(shuffle(questions.map((q, i) => ({ id: i, text: q.correctAnswer }))));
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

  const allMatched = Object.keys(matches).length === questions.length;

  return (
    <div className="game-shell">
      {feedback && (
        <div className={`feedback-toast ${feedback}`}>
          {feedback === 'correct' ? '🎉 Perfect Match!' : '❌ Some are wrong, check again!'}
        </div>
      )}

      <div className="game-header">
        <div>
          <div className="game-title">🧩 Puzzle Challenge</div>
          <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Match all questions with their correct answers
          </div>
        </div>
        <div style={{ display: 'flex', gap: 14 }}>
          <div className="game-stat" style={{ color: 'var(--accent)' }}>⚡ {xp} XP</div>
          <div className="game-stat" style={{ color: 'var(--amber)' }}>🪙 {coins}</div>
        </div>
      </div>

      <div style={{ textAlign: 'center', fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: 16 }}>
        {selectedQ !== null
          ? <span style={{ color: 'var(--amber)', fontWeight: 600 }}>✦ Now click the correct answer on the right</span>
          : 'Click a question on the left, then click its answer on the right'}
      </div>

      {/* Two-column match layout */}
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12, marginBottom: 20 }}>

        {/* LEFT — Questions */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--text-muted)', letterSpacing: '0.06em', textTransform: 'uppercase', marginBottom: 4 }}>
            Questions
          </div>
          {questions.map((q, i) => {
            const isSelected = selectedQ === i;
            const isMatched  = matches[i] !== undefined;
            const result     = results[i];
            let borderColor  = 'var(--border)';
            let bg           = 'var(--bg-surface)';
            let color        = 'var(--text-primary)';
            if (result === 'correct') { borderColor = 'var(--green)'; bg = 'var(--green-dim)'; color = 'var(--green)'; }
            else if (result === 'wrong') { borderColor = 'var(--rose)'; bg = 'var(--rose-dim)'; color = 'var(--rose)'; }
            else if (isSelected) { borderColor = 'var(--amber)'; bg = 'var(--amber-dim)'; color = 'var(--amber)'; }
            else if (isMatched) { borderColor = 'var(--accent)'; bg = 'var(--accent-dim)'; }

            return (
              <div key={i}
                onClick={() => handleQuestionClick(i)}
                style={{
                  padding: '12px 14px',
                  borderRadius: 'var(--radius-md)',
                  border: `2px solid ${borderColor}`,
                  background: bg,
                  color,
                  cursor: checked ? 'default' : 'pointer',
                  fontSize: '0.85rem',
                  fontWeight: 600,
                  lineHeight: 1.4,
                  transition: 'all 0.18s',
                  display: 'flex',
                  alignItems: 'center',
                  gap: 8,
                  minHeight: 56,
                }}>
                <span style={{ fontSize: '0.75rem', fontWeight: 800, color: 'var(--text-muted)', flexShrink: 0 }}>
                  Q{i + 1}
                </span>
                <span>{q.question}</span>
                {result === 'correct' && <span style={{ marginLeft: 'auto', flexShrink: 0 }}>✅</span>}
                {result === 'wrong'   && <span style={{ marginLeft: 'auto', flexShrink: 0 }}>❌</span>}
              </div>
            );
          })}
        </div>

        {/* RIGHT — Shuffled Answers */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--text-muted)', letterSpacing: '0.06em', textTransform: 'uppercase', marginBottom: 4 }}>
            Answers
          </div>
          {shuffledAnswers.map((ans) => {
            // Find which question this answer is matched to
            const matchedQIdx = Object.keys(matches).find(k => matches[k] === ans.text);
            const isMatched   = matchedQIdx !== undefined;
            const result      = isMatched ? results[matchedQIdx] : undefined;
            let borderColor   = 'var(--border)';
            let bg            = 'var(--bg-surface)';
            let color         = 'var(--text-primary)';
            if (result === 'correct') { borderColor = 'var(--green)'; bg = 'var(--green-dim)'; color = 'var(--green)'; }
            else if (result === 'wrong') { borderColor = 'var(--rose)'; bg = 'var(--rose-dim)'; color = 'var(--rose)'; }
            else if (isMatched) { borderColor = 'var(--accent)'; bg = 'var(--accent-dim)'; color = 'var(--accent)'; }
            else if (selectedQ !== null) { borderColor = 'var(--amber)'; }

            return (
              <div key={ans.id}
                onClick={() => handleAnswerClick(ans)}
                style={{
                  padding: '12px 14px',
                  borderRadius: 'var(--radius-md)',
                  border: `2px solid ${borderColor}`,
                  background: bg,
                  color,
                  cursor: checked ? 'default' : 'pointer',
                  fontSize: '0.88rem',
                  fontWeight: 700,
                  lineHeight: 1.4,
                  transition: 'all 0.18s',
                  minHeight: 56,
                  display: 'flex',
                  alignItems: 'center',
                  gap: 8,
                }}>
                {isMatched && (
                  <span style={{ fontSize: '0.72rem', fontWeight: 800, color: 'var(--text-muted)', flexShrink: 0 }}>
                    Q{Number(matchedQIdx) + 1}→
                  </span>
                )}
                {ans.text}
              </div>
            );
          })}
        </div>
      </div>

      <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
        <button className="btn btn-outline" onClick={handleReset} disabled={checked}>Reset</button>
        <button className="btn btn-primary" onClick={handleCheck} disabled={!allMatched || checked}>
          Check Answers ✓ ({Object.keys(matches).length}/{questions.length})
        </button>
      </div>
    </div>
  );
};

export default PuzzleChallenge;
