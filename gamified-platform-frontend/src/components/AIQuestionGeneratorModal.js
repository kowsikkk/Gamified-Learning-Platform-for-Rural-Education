import React, { useState, useEffect } from 'react';
import { generateAIQuestions, approveAIQuestions } from '../services/aiService';
import { getCourses, createQuiz } from '../services/teacherService';
import api from '../services/api';
import { audioEngine } from '../utils/audioEngine';
import './AIQuestionGeneratorModal.css';

const AIQuestionGeneratorModal = ({
  isOpen,
  onClose,
  selectedCourseId = '',
  selectedLessonId = '',
  selectedCourseTitle = '',
  onQuestionsSaved
}) => {
  const [courses, setCourses] = useState([]);
  const [lessons, setLessons] = useState([]);
  const [courseId, setCourseId] = useState(selectedCourseId ? String(selectedCourseId) : '');
  const [lessonId, setLessonId] = useState(selectedLessonId ? String(selectedLessonId) : '');
  const [topic, setTopic] = useState('');
  const [difficulty, setDifficulty] = useState('MEDIUM');
  const [studentClass, setStudentClass] = useState('5');
  const [numberOfQuestions, setNumberOfQuestions] = useState(5);
  const [questionType, setQuestionType] = useState('MCQ');
  const [language, setLanguage] = useState('en');

  const [loading, setLoading] = useState(false);
  const [generatedList, setGeneratedList] = useState([]);
  const [savingIndex, setSavingIndex] = useState(null);
  const [savedSuccessMap, setSavedSuccessMap] = useState({});
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  useEffect(() => {
    if (!isOpen) return;
    getCourses()
      .then(r => setCourses(r.data?.data || []))
      .catch(() => {});
  }, [isOpen]);

  useEffect(() => {
    if (selectedCourseId) setCourseId(String(selectedCourseId));
    if (selectedLessonId) setLessonId(String(selectedLessonId));
  }, [selectedCourseId, selectedLessonId]);

  useEffect(() => {
    if (!isOpen || !courseId) {
      setLessons([]);
      return;
    }
    api.get(`/student/lessons/${courseId}`)
      .then(r => {
        const list = r.data?.data || [];
        setLessons(list);
        const courseObj = courses.find(c => String(c.courseId) === String(courseId));
        if (courseObj?.grade) {
          setStudentClass(String(courseObj.grade));
        }
      })
      .catch(() => setLessons([]));
  }, [isOpen, courseId, courses]);

  useEffect(() => {
    if (!lessonId || lessons.length === 0) return;
    const found = lessons.find(l => String(l.lessonId) === String(lessonId));
    if (found && !topic.trim()) {
      setTopic(found.title || '');
    }
  }, [lessonId, lessons, topic]);

  if (!isOpen) return null;

  const activeCourse = courses.find(c => String(c.courseId) === String(courseId));
  const activeLesson = lessons.find(l => String(l.lessonId) === String(lessonId));

  const validateQuestionBeforeSave = (q, index) => {
    if (!q.question || !q.question.trim()) {
      return `Question #${index + 1}: Question text is required.`;
    }
    if (!q.correctAnswer || !q.correctAnswer.trim()) {
      return `Question #${index + 1}: Correct answer must be selected.`;
    }
    const qType = (q.questionType || questionType || 'MCQ').toUpperCase();
    if (qType === 'MCQ') {
      const opts = [q.option1, q.option2, q.option3, q.option4].map(o => (o || '').trim());
      if (opts.some(o => !o)) {
        return `Question #${index + 1}: All 4 options are required for MCQ.`;
      }
      if (!opts.some(o => o.toLowerCase() === q.correctAnswer.trim().toLowerCase())) {
        return `Question #${index + 1}: Correct answer must match one of the 4 options.`;
      }
    } else if (qType === 'TRUE_FALSE') {
      if (!['true', 'false'].includes(q.correctAnswer.trim().toLowerCase())) {
        return `Question #${index + 1}: Correct answer must be True or False.`;
      }
    }
    return null;
  };

  const runGeneration = async () => {
    const effectiveTopic = topic.trim() || activeLesson?.title || '';
    if (!effectiveTopic && !lessonId) {
      setError('Please select a Chapter/Lesson or enter a Topic.');
      return;
    }

    setError('');
    setSuccessMsg('');
    setLoading(true);
    audioEngine.playClick();

    try {
      const res = await generateAIQuestions({
        topic: effectiveTopic,
        subject: activeCourse?.title || selectedCourseTitle || '',
        difficulty,
        studentClass,
        numberOfQuestions: Number(numberOfQuestions),
        questionType,
        language,
        lessonId: lessonId ? Number(lessonId) : null
      });

      const list = res.data?.data || [];
      if (list.length === 0) {
        setError('No valid questions were produced. Please refine your lesson content or topic and try again.');
      }
      setGeneratedList(list);
      setSavedSuccessMap({});
      audioEngine.playLevelUp();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to generate questions. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleGenerate = async (e) => {
    e.preventDefault();
    await runGeneration();
  };

  const handleUpdateField = (index, field, value) => {
    setGeneratedList(prev => {
      const updated = [...prev];
      updated[index] = { ...updated[index], [field]: value };
      return updated;
    });
  };

  const handleDeleteQuestion = (index) => {
    audioEngine.playClick();
    setGeneratedList(prev => prev.filter((_, i) => i !== index));
    setSavedSuccessMap({});
  };

  const handleSaveToDatabase = async (q, index) => {
    if (!lessonId) {
      setError('Please select a Chapter / Lesson before approving and saving questions.');
      return;
    }
    const validationErr = validateQuestionBeforeSave(q, index);
    if (validationErr) {
      setError(validationErr);
      return;
    }

    setError('');
    setSavingIndex(index);
    try {
      await createQuiz({
        lessonId: Number(lessonId),
        question: q.question.trim(),
        option1: q.option1 || 'True',
        option2: q.option2 || 'False',
        option3: q.option3 || '',
        option4: q.option4 || '',
        correctAnswer: q.correctAnswer.trim(),
        xpReward: Number(q.xpReward) || 20
      });

      setSavedSuccessMap(prev => ({ ...prev, [index]: true }));
      setSuccessMsg(`Approved and saved Question #${index + 1} to the lesson.`);
      audioEngine.playCoin();
      if (onQuestionsSaved) onQuestionsSaved();
    } catch (err) {
      setError('Failed to save quiz question: ' + (err.response?.data?.message || err.message));
    } finally {
      setSavingIndex(null);
    }
  };

  const handleSaveAll = async () => {
    if (!lessonId) {
      setError('Please select a Chapter / Lesson before approving and saving all questions.');
      return;
    }

    const pendingItems = generatedList
      .map((q, idx) => ({ q, idx }))
      .filter(({ idx }) => !savedSuccessMap[idx]);

    if (pendingItems.length === 0) return;

    for (const { q, idx } of pendingItems) {
      const validationErr = validateQuestionBeforeSave(q, idx);
      if (validationErr) {
        setError(validationErr);
        return;
      }
    }

    setError('');
    setLoading(true);
    try {
      await approveAIQuestions({
        lessonId: Number(lessonId),
        questions: pendingItems.map(({ q }) => ({
          lessonId: Number(lessonId),
          question: q.question.trim(),
          option1: q.option1 || 'True',
          option2: q.option2 || 'False',
          option3: q.option3 || '',
          option4: q.option4 || '',
          correctAnswer: q.correctAnswer.trim(),
          xpReward: Number(q.xpReward) || 20
        }))
      });

      const nextSaved = { ...savedSuccessMap };
      pendingItems.forEach(({ idx }) => { nextSaved[idx] = true; });
      setSavedSuccessMap(nextSaved);
      setSuccessMsg(`Approved and saved ${pendingItems.length} question(s) to the lesson!`);
      audioEngine.playLevelUp();
      if (onQuestionsSaved) onQuestionsSaved();
    } catch (err) {
      setError('Approval save failed: ' + (err.response?.data?.message || err.message));
    } finally {
      setLoading(false);
    }
  };

  const batchFallback = generatedList.some(q => q.fallbackUsed || q.provider === 'RuleBasedEducationalAI');
  const batchSchemaOk = generatedList.length > 0 && generatedList.every(q => q.schemaValidated !== false);
  const batchFallbackReason = generatedList.find(q => q.fallbackReason)?.fallbackReason || '';
  const batchProviderLabel = generatedList.length > 0
    ? (batchFallback ? '⚙️ Rule-Based Fallback (Not Gemini)' : '✨ Google Gemini AI')
    : null;

  return (
    <div className="ai-gen-overlay" onClick={onClose}>
      <div className="ai-gen-modal" onClick={e => e.stopPropagation()}>
        {/* Top Bar */}
        <div className="ai-gen-topbar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ fontSize: '1.6rem' }}>✨</span>
            <div>
              <h3 style={{ margin: 0, color: 'var(--text-primary)' }}>AI Quiz Question Generator</h3>
              <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                Teacher Review &amp; Approval • {activeCourse?.title || selectedCourseTitle || 'Lesson-Grounded Practice'}
              </span>
            </div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            {batchProviderLabel && (
              <span className={`ai-gen-provider-pill ${batchFallback ? 'pill-fallback' : 'pill-gemini'}`}>
                {batchProviderLabel}
              </span>
            )}
            <button className="ai-gen-close" onClick={onClose} aria-label="Close">✕</button>
          </div>
        </div>

        <div className="ai-gen-body">
          {/* Generator Config Form */}
          <form className="ai-gen-form" onSubmit={handleGenerate}>
            {error && <div className="alert alert-error" style={{ marginBottom: 12 }}>{error}</div>}
            {successMsg && <div className="ai-gen-success-banner">{successMsg}</div>}

            <div className="ai-gen-row-2">
              <div className="form-group" style={{ flex: 1, minWidth: 180 }}>
                <label>Subject / Course</label>
                <select
                  value={courseId}
                  onChange={e => {
                    setCourseId(e.target.value);
                    setLessonId('');
                  }}
                >
                  <option value="">Select subject / course</option>
                  {courses.map(c => (
                    <option key={c.courseId} value={c.courseId}>
                      {c.title} (Class {c.grade})
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-group" style={{ flex: 1, minWidth: 180 }}>
                <label>Chapter / Lesson *</label>
                <select
                  value={lessonId}
                  onChange={e => {
                    const val = e.target.value;
                    setLessonId(val);
                    const found = lessons.find(l => String(l.lessonId) === val);
                    if (found) setTopic(found.title || '');
                  }}
                >
                  <option value="">Select chapter / lesson</option>
                  {lessons.map(l => (
                    <option key={l.lessonId} value={l.lessonId}>{l.title}</option>
                  ))}
                </select>
              </div>
            </div>

            <div className="ai-gen-row-2">
              <div className="form-group" style={{ flex: 2 }}>
                <label>Topic / Concept Focus *</label>
                <input
                  type="text"
                  placeholder="Auto-filled from lesson or enter focus topic..."
                  value={topic}
                  onChange={e => setTopic(e.target.value)}
                />
              </div>

              <div className="form-group" style={{ flex: 1 }}>
                <label>Target Class</label>
                <select value={studentClass} onChange={e => setStudentClass(e.target.value)}>
                  {[1, 2, 3, 4, 5, 6, 7, 8].map(c => (
                    <option key={c} value={c}>Class {c}</option>
                  ))}
                </select>
              </div>
            </div>

            <div className="ai-gen-row-3">
              <div className="form-group">
                <label>Difficulty</label>
                <select value={difficulty} onChange={e => setDifficulty(e.target.value)}>
                  <option value="EASY">Easy</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HARD">Hard</option>
                </select>
              </div>

              <div className="form-group">
                <label>Question Type</label>
                <select value={questionType} onChange={e => setQuestionType(e.target.value)}>
                  <option value="MCQ">Multiple Choice (MCQ)</option>
                  <option value="TRUE_FALSE">True / False</option>
                  <option value="FILL_IN_BLANK">Fill in the Blank</option>
                  <option value="SHORT_ANSWER">Short Conceptual</option>
                </select>
              </div>

              <div className="form-group">
                <label>Question Count</label>
                <input
                  type="number"
                  min="1"
                  max="10"
                  value={numberOfQuestions}
                  onChange={e => setNumberOfQuestions(e.target.value)}
                />
              </div>

              <div className="form-group">
                <label>Language</label>
                <select value={language} onChange={e => setLanguage(e.target.value)}>
                  <option value="en">English</option>
                  <option value="ta">தமிழ் (Tamil)</option>
                </select>
              </div>
            </div>

            {batchFallback && batchFallbackReason && (
              <div className="alert alert-error" style={{ marginTop: 8, marginBottom: 8, fontSize: '0.8rem' }}>
                ⚠️ Gemini unavailable — showing Rule-Based Fallback questions: {batchFallbackReason}
              </div>
            )}
            {generatedList.length > 0 && (
              <div style={{ fontSize: '0.76rem', color: batchSchemaOk ? 'var(--green)' : '#f59e0b', marginBottom: 6 }}>
                {batchSchemaOk
                  ? '✓ Formal Draft-07 JSON Schema & semantic validation passed'
                  : 'ℹ️ Fallback questions generated locally; review carefully before approving.'}
              </div>
            )}

            <div style={{ display: 'flex', gap: 10, marginTop: 10 }}>
              <button type="submit" className="btn btn-primary ai-gen-submit-btn" style={{ marginTop: 0, flex: 2 }} disabled={loading}>
                {loading ? '✨ Generating & Validating Questions...' : '✨ Generate Questions'}
              </button>
              {generatedList.length > 0 && (
                <button
                  type="button"
                  className="btn btn-outline"
                  style={{ flex: 1 }}
                  onClick={runGeneration}
                  disabled={loading}
                >
                  ↻ Regenerate
                </button>
              )}
            </div>
          </form>

          {/* Generated Questions List for Teacher Review & Approval */}
          {generatedList.length > 0 && (
            <div className="ai-gen-results-wrap">
              <div className="ai-gen-results-header">
                <div>
                  <h4 style={{ margin: 0 }}>Review, Edit &amp; Approve Questions ({generatedList.length})</h4>
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                    Questions are NOT saved until you approve them. Edit or remove any question below.
                  </span>
                </div>
                {lessonId && (
                  <button
                    type="button"
                    className="btn btn-primary"
                    style={{ fontSize: '0.82rem', padding: '8px 14px' }}
                    onClick={handleSaveAll}
                    disabled={loading}
                  >
                    ✅ Approve &amp; Save All
                  </button>
                )}
              </div>

              <div className="ai-questions-list">
                {generatedList.map((q, idx) => {
                  const qType = (q.questionType || questionType || 'MCQ').toUpperCase();
                  const optionChoices = qType === 'TRUE_FALSE'
                    ? ['True', 'False']
                    : ['option1', 'option2', 'option3', 'option4'].map(k => q[k]).filter(v => v && v.trim());

                  return (
                    <div key={idx} className={`ai-q-card ${savedSuccessMap[idx] ? 'q-saved' : ''}`}>
                      <div className="ai-q-header">
                        <span className="ai-q-number">Q{idx + 1} • {qType}</span>
                        <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
                          <span className="badge-chip" style={{ fontSize: '0.7rem' }}>{q.difficulty}</span>
                          <span className="badge-chip" style={{ fontSize: '0.7rem' }}>{q.xpReward} XP</span>
                          {savedSuccessMap[idx] ? (
                            <span style={{ color: 'var(--green)', fontSize: '0.78rem', fontWeight: 700 }}>
                              ✓ Saved in DB
                            </span>
                          ) : (
                            <button
                              type="button"
                              className="ai-q-delete-btn"
                              onClick={() => handleDeleteQuestion(idx)}
                              title="Remove question"
                            >
                              🗑️ Remove
                            </button>
                          )}
                        </div>
                      </div>

                      <div className="form-group">
                        <label style={{ fontSize: '0.75rem' }}>Question</label>
                        <input
                          type="text"
                          value={q.question}
                          onChange={e => handleUpdateField(idx, 'question', e.target.value)}
                        />
                      </div>

                      {qType !== 'FILL_IN_BLANK' && qType !== 'SHORT_ANSWER' && (
                        <div className="grid-2" style={{ gap: 8 }}>
                          {(qType === 'TRUE_FALSE' ? ['option1', 'option2'] : ['option1', 'option2', 'option3', 'option4']).map((optKey, oIdx) => (
                            <div className="form-group" key={optKey} style={{ margin: 0 }}>
                              <label style={{ fontSize: '0.72rem' }}>Option {String.fromCharCode(65 + oIdx)}</label>
                              <input
                                type="text"
                                value={q[optKey] || ''}
                                readOnly={qType === 'TRUE_FALSE'}
                                onChange={e => handleUpdateField(idx, optKey, e.target.value)}
                              />
                            </div>
                          ))}
                        </div>
                      )}

                      <div className="ai-q-footer">
                        <div className="form-group" style={{ flex: 1, margin: 0 }}>
                          <label style={{ fontSize: '0.72rem' }}>Correct Answer</label>
                          {optionChoices.length >= 2 && (qType === 'MCQ' || qType === 'TRUE_FALSE') ? (
                            <select
                              value={q.correctAnswer || ''}
                              onChange={e => handleUpdateField(idx, 'correctAnswer', e.target.value)}
                              style={{ borderColor: 'var(--green)' }}
                            >
                              <option value="">Select correct answer</option>
                              {optionChoices.map((opt, oIdx) => (
                                <option key={oIdx} value={opt}>{opt}</option>
                              ))}
                            </select>
                          ) : (
                            <input
                              type="text"
                              value={q.correctAnswer || ''}
                              onChange={e => handleUpdateField(idx, 'correctAnswer', e.target.value)}
                              style={{ borderColor: 'var(--green)' }}
                            />
                          )}
                        </div>
                        <button
                          type="button"
                          className="btn btn-primary"
                          style={{ padding: '6px 14px', fontSize: '0.8rem', alignSelf: 'flex-end' }}
                          onClick={() => handleSaveToDatabase(q, idx)}
                          disabled={savingIndex === idx || savedSuccessMap[idx] || !lessonId}
                        >
                          {savedSuccessMap[idx] ? '✓ Approved & Saved' : savingIndex === idx ? 'Saving...' : '✅ Approve & Save'}
                        </button>
                      </div>

                      {q.explanation && (
                        <div className="ai-q-explanation">
                          💡 <strong>Explanation:</strong> {q.explanation}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default AIQuestionGeneratorModal;
