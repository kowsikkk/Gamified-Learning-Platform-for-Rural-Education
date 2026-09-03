import React, { useState } from 'react';
import { generateAIQuestions } from '../services/aiService';
import { createQuiz } from '../services/teacherService';
import { audioEngine } from '../utils/audioEngine';
import './AIQuestionGeneratorModal.css';

const AIQuestionGeneratorModal = ({ isOpen, onClose, selectedLessonId, selectedCourseTitle, onQuestionsSaved }) => {
  const [topic, setTopic] = useState('');
  const [difficulty, setDifficulty] = useState('MEDIUM');
  const [studentClass, setStudentClass] = useState('5');
  const [numberOfQuestions, setNumberOfQuestions] = useState(5);
  const [questionType, setQuestionType] = useState('MCQ');

  const [loading, setLoading] = useState(false);
  const [generatedList, setGeneratedList] = useState([]);
  const [savingIndex, setSavingIndex] = useState(null);
  const [savedSuccessMap, setSavedSuccessMap] = useState({});
  const [error, setError] = useState('');

  if (!isOpen) return null;

  const handleGenerate = async (e) => {
    e.preventDefault();
    if (!topic.trim()) {
      setError('Please enter a topic or concept name');
      return;
    }
    setError('');
    setLoading(true);
    audioEngine.playClick();

    try {
      const res = await generateAIQuestions({
        topic,
        difficulty,
        studentClass,
        numberOfQuestions: Number(numberOfQuestions),
        questionType,
        lessonId: selectedLessonId ? Number(selectedLessonId) : null
      });

      setGeneratedList(res.data.data || []);
      setSavedSuccessMap({});
      audioEngine.playLevelUp();
    } catch (err) {
      setError('Failed to generate questions. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleUpdateField = (index, field, value) => {
    setGeneratedList(prev => {
      const updated = [...prev];
      updated[index] = { ...updated[index], [field]: value };
      return updated;
    });
  };

  const handleSaveToDatabase = async (q, index) => {
    if (!selectedLessonId) {
      alert('Please select a Lesson before saving questions to database!');
      return;
    }
    setSavingIndex(index);
    try {
      await createQuiz({
        lessonId: Number(selectedLessonId),
        question: q.question,
        option1: q.option1 || 'True',
        option2: q.option2 || 'False',
        option3: q.option3 || '',
        option4: q.option4 || '',
        correctAnswer: q.correctAnswer,
        xpReward: q.xpReward || 20
      });

      setSavedSuccessMap(prev => ({ ...prev, [index]: true }));
      audioEngine.playCoin();
      if (onQuestionsSaved) onQuestionsSaved();
    } catch (err) {
      alert('Failed to save quiz question: ' + (err.response?.data?.message || err.message));
    } finally {
      setSavingIndex(null);
    }
  };

  const handleSaveAll = async () => {
    if (!selectedLessonId) {
      alert('Please select a Lesson in the form behind to attach these questions to!');
      return;
    }
    setLoading(true);
    let count = 0;
    for (let i = 0; i < generatedList.length; i++) {
      if (!savedSuccessMap[i]) {
        try {
          const q = generatedList[i];
          await createQuiz({
            lessonId: Number(selectedLessonId),
            question: q.question,
            option1: q.option1 || 'True',
            option2: q.option2 || 'False',
            option3: q.option3 || '',
            option4: q.option4 || '',
            correctAnswer: q.correctAnswer,
            xpReward: q.xpReward || 20
          });
          setSavedSuccessMap(prev => ({ ...prev, [i]: true }));
          count++;
        } catch (e) {}
      }
    }
    setLoading(false);
    audioEngine.playLevelUp();
    alert(`Successfully saved ${count} questions to the lesson!`);
    if (onQuestionsSaved) onQuestionsSaved();
  };

  return (
    <div className="ai-gen-overlay" onClick={onClose}>
      <div className="ai-gen-modal" onClick={e => e.stopPropagation()}>
        {/* Top Bar */}
        <div className="ai-gen-topbar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ fontSize: '1.6rem' }}>✨</span>
            <div>
              <h3 style={{ margin: 0, color: 'var(--text-primary)' }}>AI Question Generator</h3>
              <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                Teacher Assistant • {selectedCourseTitle ? `Course: ${selectedCourseTitle}` : 'Create Practice Sets'}
              </span>
            </div>
          </div>
          <button className="ai-gen-close" onClick={onClose}>✕</button>
        </div>

        <div className="ai-gen-body">
          {/* Generator Config Form */}
          <form className="ai-gen-form" onSubmit={handleGenerate}>
            {error && <div className="alert alert-error" style={{ marginBottom: 12 }}>{error}</div>}

            <div className="ai-gen-row-2">
              <div className="form-group" style={{ flex: 2 }}>
                <label>Topic / Concept *</label>
                <input
                  type="text"
                  placeholder="e.g. Photosynthesis, Fractions, Water Cycle, Solar System..."
                  value={topic}
                  onChange={e => setTopic(e.target.value)}
                  required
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
                <label>Number of Questions</label>
                <input
                  type="number"
                  min="1"
                  max="10"
                  value={numberOfQuestions}
                  onChange={e => setNumberOfQuestions(e.target.value)}
                />
              </div>
            </div>

            <button type="submit" className="btn btn-primary ai-gen-submit-btn" disabled={loading}>
              {loading ? '✨ Generating Questions with AI...' : '✨ Generate Questions using AI'}
            </button>
          </form>

          {/* Generated Questions List for Review & Edit */}
          {generatedList.length > 0 && (
            <div className="ai-gen-results-wrap">
              <div className="ai-gen-results-header">
                <div>
                  <h4 style={{ margin: 0 }}>Review &amp; Edit Generated Questions ({generatedList.length})</h4>
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                    Make adjustments if needed, then save individually or batch-save to database.
                  </span>
                </div>
                {selectedLessonId && (
                  <button
                    className="btn btn-outline"
                    style={{ borderColor: 'var(--accent)', color: 'var(--accent)', fontSize: '0.82rem' }}
                    onClick={handleSaveAll}
                    disabled={loading}
                  >
                    💾 Save All to Lesson
                  </button>
                )}
              </div>

              <div className="ai-questions-list">
                {generatedList.map((q, idx) => (
                  <div key={idx} className={`ai-q-card ${savedSuccessMap[idx] ? 'q-saved' : ''}`}>
                    <div className="ai-q-header">
                      <span className="ai-q-number">Q{idx + 1}</span>
                      <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
                        <span className="badge-chip" style={{ fontSize: '0.7rem' }}>{q.difficulty}</span>
                        <span className="badge-chip" style={{ fontSize: '0.7rem' }}>{q.xpReward} XP</span>
                        {savedSuccessMap[idx] && (
                          <span style={{ color: 'var(--green)', fontSize: '0.78rem', fontWeight: 700 }}>
                            ✓ Saved in DB
                          </span>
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

                    <div className="grid-2" style={{ gap: 8 }}>
                      {['option1', 'option2', 'option3', 'option4'].map((optKey, oIdx) => (
                        <div className="form-group" key={optKey} style={{ margin: 0 }}>
                          <label style={{ fontSize: '0.72rem' }}>Option {String.fromCharCode(65 + oIdx)}</label>
                          <input
                            type="text"
                            value={q[optKey] || ''}
                            onChange={e => handleUpdateField(idx, optKey, e.target.value)}
                          />
                        </div>
                      ))}
                    </div>

                    <div className="ai-q-footer">
                      <div className="form-group" style={{ flex: 1, margin: 0 }}>
                        <label style={{ fontSize: '0.72rem' }}>Correct Answer</label>
                        <input
                          type="text"
                          value={q.correctAnswer}
                          onChange={e => handleUpdateField(idx, 'correctAnswer', e.target.value)}
                          style={{ borderColor: 'var(--green)' }}
                        />
                      </div>
                      <button
                        type="button"
                        className="btn btn-primary"
                        style={{ padding: '6px 14px', fontSize: '0.8rem', alignSelf: 'flex-end' }}
                        onClick={() => handleSaveToDatabase(q, idx)}
                        disabled={savingIndex === idx || savedSuccessMap[idx] || !selectedLessonId}
                      >
                        {savedSuccessMap[idx] ? '✓ Saved' : savingIndex === idx ? 'Saving...' : '💾 Save to DB'}
                      </button>
                    </div>

                    {q.explanation && (
                      <div className="ai-q-explanation">
                        💡 <strong>Explanation:</strong> {q.explanation}
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default AIQuestionGeneratorModal;
