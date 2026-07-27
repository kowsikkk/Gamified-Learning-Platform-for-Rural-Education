import { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { getQuiz, submitQuiz, getProgress } from '../../services/studentService';
import './Student.css';

const Quiz = () => {
  const { lessonId } = useParams();
  const navigate = useNavigate();

  const [questions, setQuestions]       = useState([]);
  const [current, setCurrent]           = useState(0);
  const [selected, setSelected]         = useState(null);
  const [answers, setAnswers]           = useState([]);
  const [correctAnswers, setCorrectAnswers] = useState(0);
  const [xpEarned, setXpEarned]         = useState(0);
  const [coinsEarned, setCoinsEarned]   = useState(0);
  const [finished, setFinished]         = useState(false);
  const [submitting, setSubmitting]     = useState(false);
  const [submitError, setSubmitError]   = useState('');
  const [xpGained, setXpGained]         = useState(0);   // extra XP added this attempt
  const [coinsGained, setCoinsGained]   = useState(0);   // extra coins added this attempt
  const [loading, setLoading]           = useState(true);
  const [loadError, setLoadError]       = useState('');
  const [prevProgress, setPrevProgress] = useState(null); // previous best progress record

  useEffect(() => {
    Promise.all([getQuiz(lessonId), getProgress()])
      .then(([quizRes, progressRes]) => {
        setQuestions(quizRes.data.data || []);
        const prev = (progressRes.data.data || []).find(
          p => String(p.lesson?.lessonId) === String(lessonId)
        );
        setPrevProgress(prev || null);
      })
      .catch(() => setLoadError('Failed to load quiz. Please try again.'))
      .finally(() => setLoading(false));
  }, [lessonId]);

  // Block browser back while quiz is active
  useEffect(() => {
    if (!finished && questions.length > 0) {
      window.history.pushState(null, '', window.location.href);
      const block = () => window.history.pushState(null, '', window.location.href);
      window.addEventListener('popstate', block);
      return () => window.removeEventListener('popstate', block);
    }
  }, [finished, questions.length]);

  const handleNext = () => {
    const q = questions[current];
    const isCorrect = selected === q.correctAnswer;
    const newAnswers = [...answers, { selected, correct: q.correctAnswer, isCorrect }];
    setAnswers(newAnswers);

    let newCorrect = correctAnswers;
    let newXp      = xpEarned;
    let newCoins   = coinsEarned;
    if (isCorrect) {
      newCorrect += 1;
      newXp      += q.xpReward || 20;
      newCoins   += 5;
    }
    setCorrectAnswers(newCorrect);
    setXpEarned(newXp);
    setCoinsEarned(newCoins);

    if (current + 1 >= questions.length) {
      handleFinish(newAnswers, newCorrect, newXp, newCoins);
    } else {
      setCurrent(c => c + 1);
      setSelected(null);
    }
  };

  const handleFinish = async (finalAnswers, finalCorrect, finalXp, finalCoins) => {
    setFinished(true);
    setSubmitting(true);
    setSubmitError('');

    // Calculate how much extra XP/coins will actually be added (diff logic)
    const prevXp    = prevProgress?.xpAwarded    ?? 0;
    const prevCoins = prevProgress?.coinsAwarded ?? 0;
    const gained    = Math.max(0, finalXp    - prevXp);
    const gainedC   = Math.max(0, finalCoins - prevCoins);
    setXpGained(gained);
    setCoinsGained(gainedC);

    try {
      await submitQuiz({
        lessonId:       Number(lessonId),
        score:          Math.round((finalCorrect / questions.length) * 100),
        xpEarned:       finalXp,
        coinsEarned:    finalCoins,
        totalQuestions: questions.length,
        correctAnswers: finalCorrect,
      });
    } catch (e) {
      setSubmitError(
        e.response?.data?.message || 'Could not save results. Your score was not recorded.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  // ── Loading / error ────────────────────────────────────────
  if (loading) return <div className="loading">Loading quiz...</div>;

  if (loadError) return (
    <div className="page">
      <div className="card" style={{ textAlign: 'center', padding: 40 }}>
        <p style={{ color: 'var(--rose)', marginBottom: 16 }}>{loadError}</p>
        <button className="btn btn-outline" onClick={() => navigate(-1)}>Go Back</button>
      </div>
    </div>
  );

  if (questions.length === 0) return (
    <div className="page">
      <div className="card" style={{ textAlign: 'center', padding: 40 }}>
        <p style={{ color: 'var(--text-muted)', marginBottom: 16 }}>
          No quiz questions available for this lesson yet.
        </p>
        <button className="btn btn-outline" onClick={() => navigate(-1)}>Go Back</button>
      </div>
    </div>
  );

  // ── Result screen ──────────────────────────────────────────
  if (finished) {
    const pct      = Math.round((correctAnswers / questions.length) * 100);
    const bestScore = prevProgress ? Math.max(prevProgress.bestScore ?? prevProgress.score ?? 0, pct) : pct;
    const isRetake  = prevProgress !== null;
    const grade = pct >= 80 ? { label: 'Excellent',  color: 'var(--green)' }
                : pct >= 50 ? { label: 'Good',        color: 'var(--amber)' }
                :             { label: 'Keep Trying', color: 'var(--rose)'  };

    return (
      <div className="page">
        <div className="quiz-container">

          <div className="card quiz-result" style={{ marginBottom: 20 }}>
            <div style={{ fontSize: '0.75rem', fontWeight: 700, letterSpacing: '0.1em',
              color: grade.color, textTransform: 'uppercase', marginBottom: 6 }}>
              {grade.label}
            </div>
            <h2 style={{ marginBottom: 4 }}>Quiz Complete</h2>

            {submitting && (
              <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem', marginBottom: 16 }}>
                Saving your results...
              </p>
            )}
            {!submitting && !submitError && (
              <p style={{ color: 'var(--green)', fontSize: '0.85rem', marginBottom: 16 }}>
                Results saved successfully
              </p>
            )}
            {submitError && (
              <div className="alert alert-error" style={{ marginBottom: 16 }}>{submitError}</div>
            )}

            {/* Score row: current score + best score */}
            <div style={{ display: 'flex', justifyContent: 'center', gap: 32, marginBottom: 24 }}>
              <div style={{ textAlign: 'center' }}>
                <div style={{ fontSize: '2.4rem', fontWeight: 700, color: grade.color }}>{pct}%</div>
                <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 4 }}>This Attempt</div>
              </div>
              <div style={{ width: 1, background: 'var(--border)' }} />
              <div style={{ textAlign: 'center' }}>
                <div style={{ fontSize: '2.4rem', fontWeight: 700, color: 'var(--text-primary)' }}>
                  {correctAnswers}/{questions.length}
                </div>
                <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 4 }}>Correct</div>
              </div>
              {isRetake && (
                <>
                  <div style={{ width: 1, background: 'var(--border)' }} />
                  <div style={{ textAlign: 'center' }}>
                    <div style={{ fontSize: '2.4rem', fontWeight: 700, color: 'var(--accent)' }}>{bestScore}%</div>
                    <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 4 }}>Best Score</div>
                  </div>
                </>
              )}
            </div>

            {/* XP / Coins gained this attempt */}
            <div style={{ display: 'flex', gap: 14, justifyContent: 'center', marginBottom: 24 }}>
              <div style={{ background: 'var(--accent-dim)', border: '1px solid var(--accent)',
                borderRadius: 'var(--radius-md)', padding: '10px 22px', textAlign: 'center' }}>
                <div style={{ fontSize: '1.3rem', fontWeight: 700, color: 'var(--accent)' }}>
                  +{xpGained}
                </div>
                <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)', marginTop: 2 }}>
                  XP {isRetake ? 'Added' : 'Earned'}
                </div>
              </div>
              <div style={{ background: 'var(--amber-dim)', border: '1px solid var(--amber)',
                borderRadius: 'var(--radius-md)', padding: '10px 22px', textAlign: 'center' }}>
                <div style={{ fontSize: '1.3rem', fontWeight: 700, color: 'var(--amber)' }}>
                  +{coinsGained}
                </div>
                <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)', marginTop: 2 }}>
                  Coins {isRetake ? 'Added' : 'Earned'}
                </div>
              </div>
            </div>

            {isRetake && xpGained === 0 && (
              <p style={{ textAlign: 'center', fontSize: '0.82rem', color: 'var(--text-muted)', marginBottom: 16 }}>
                No extra XP — beat your best score to earn more!
              </p>
            )}

            {pct === 100 && (
              <div className="badge-chip" style={{ fontSize: '0.85rem', padding: '6px 16px', marginBottom: 18 }}>
                Perfect Score 🎯
              </div>
            )}

            <div style={{ display: 'flex', gap: 12, justifyContent: 'center', flexWrap: 'wrap' }}>
              <button className="btn btn-outline" onClick={() => navigate(-1)}>Back to Lessons</button>
              <button className="btn btn-primary"
                onClick={() => navigate('/student/dashboard', { state: { refresh: true } })}>
                View Dashboard
              </button>
            </div>
          </div>

          {/* Answer review */}
          <div className="card" style={{ padding: '22px 24px' }}>
            <h3 style={{ marginBottom: 18 }}>Answer Review</h3>
            {questions.map((q, qi) => {
              const ans  = answers[qi];
              const opts = [q.option1, q.option2, q.option3, q.option4].filter(Boolean);
              return (
                <div key={q.quizId} style={{
                  marginBottom: 20, paddingBottom: 20,
                  borderBottom: qi < questions.length - 1 ? '1px solid var(--border-light)' : 'none',
                }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 10 }}>
                    <span style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--text-muted)' }}>
                      Q{qi + 1}
                    </span>
                    <span style={{
                      fontSize: '0.72rem', fontWeight: 700, padding: '2px 10px', borderRadius: 99,
                      background: ans?.isCorrect ? 'var(--green-dim)' : 'var(--rose-dim)',
                      color:      ans?.isCorrect ? 'var(--green)'     : 'var(--rose)',
                      border: `1px solid ${ans?.isCorrect ? 'rgba(52,211,153,0.3)' : 'rgba(248,113,113,0.3)'}`,
                    }}>
                      {ans?.isCorrect ? 'Correct' : 'Incorrect'}
                    </span>
                  </div>

                  <div style={{ fontWeight: 600, color: 'var(--text-primary)', marginBottom: 12, lineHeight: 1.5 }}>
                    {q.question}
                  </div>

                  {opts.map((opt, oi) => {
                    const isCorrect = opt === q.correctAnswer;
                    const isWrong   = opt === ans?.selected && !isCorrect;
                    let bg = 'var(--bg-surface)', border = 'var(--border-light)',
                        color = 'var(--text-secondary)', label = null;
                    if (isCorrect) {
                      bg = 'var(--green-dim)'; border = 'rgba(52,211,153,0.4)';
                      color = 'var(--green)';  label  = 'Correct Answer';
                    } else if (isWrong) {
                      bg = 'var(--rose-dim)';  border = 'rgba(248,113,113,0.4)';
                      color = 'var(--rose)';   label  = 'Your Answer';
                    }
                    return (
                      <div key={oi} style={{
                        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                        padding: '9px 14px', marginBottom: 6,
                        background: bg, border: `1px solid ${border}`,
                        borderRadius: 'var(--radius-md)', color, fontSize: '0.88rem',
                      }}>
                        <span>
                          <span style={{ fontWeight: 700, marginRight: 8, fontSize: '0.78rem',
                            color: isCorrect || isWrong ? color : 'var(--text-muted)' }}>
                            {String.fromCharCode(65 + oi)}
                          </span>
                          {opt}
                        </span>
                        {label && (
                          <span style={{ fontSize: '0.72rem', fontWeight: 700, opacity: 0.85 }}>
                            {label}
                          </span>
                        )}
                      </div>
                    );
                  })}
                </div>
              );
            })}
          </div>

        </div>
      </div>
    );
  }

  // ── Question screen ────────────────────────────────────────
  const q       = questions[current];
  const options = [q.option1, q.option2, q.option3, q.option4].filter(Boolean);
  const barWidth = (current / questions.length) * 100;
  const isLast   = current + 1 >= questions.length;

  return (
    <div className="page">
      <div className="quiz-container">

        {prevProgress && (
          <div style={{ textAlign: 'center', marginBottom: 10, fontSize: '0.82rem', color: 'var(--text-muted)' }}>
            🏆 Your best score: <strong style={{ color: 'var(--accent)' }}>
              {prevProgress.bestScore ?? prevProgress.score ?? 0}%
            </strong>
          </div>
        )}

        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <span style={{ fontSize: '0.82rem', color: 'var(--text-muted)', fontWeight: 600 }}>
            Question {current + 1} of {questions.length}
          </span>
          <div style={{ display: 'flex', gap: 14, fontSize: '0.82rem' }}>
            <span style={{ color: 'var(--accent)', fontWeight: 600 }}>XP {xpEarned}</span>
            <span style={{ color: 'var(--amber)', fontWeight: 600 }}>Coins {coinsEarned}</span>
          </div>
        </div>

        <div className="progress-bar-wrap" style={{ marginBottom: 20 }}>
          <div className="progress-bar-fill" style={{ width: `${barWidth}%` }} />
        </div>

        <div className="card" style={{ padding: '28px 28px 24px' }}>
          <div className="question-text">{q.question}</div>

          {options.map((opt, i) => (
            <button
              key={i}
              className={`option-btn ${selected === opt ? 'selected' : ''}`}
              onClick={() => setSelected(opt)}
            >
              <span style={{ fontWeight: 700, marginRight: 10, color: 'var(--text-muted)', fontSize: '0.82rem' }}>
                {String.fromCharCode(65 + i)}
              </span>
              {opt}
            </button>
          ))}

          <div style={{ marginTop: 18 }}>
            <button
              className="btn btn-primary"
              style={{ width: '100%' }}
              onClick={handleNext}
              disabled={!selected}
            >
              {isLast ? 'Finish Quiz' : 'Next Question'}
            </button>
          </div>
        </div>

      </div>
    </div>
  );
};

export default Quiz;
