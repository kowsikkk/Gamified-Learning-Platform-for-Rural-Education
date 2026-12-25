import React, { useState, useEffect } from 'react';
import { generateAIStory } from '../services/aiService';
import { offlineStorage } from '../utils/offlineStorage';
import { audioEngine } from '../utils/audioEngine';
import './AIStoryModal.css';

const AIStoryModal = ({ lesson, isOpen, onClose, studentClass = '5' }) => {
  const [story, setStory] = useState(null);
  const [loading, setLoading] = useState(true);
  const [selectedClass, setSelectedClass] = useState(studentClass);
  const [language, setLanguage] = useState('en');
  const [isPlaying, setIsPlaying] = useState(false);

  useEffect(() => {
    if (isOpen && lesson) {
      fetchStory(selectedClass, language);
    }
    return () => {
      window.speechSynthesis?.cancel();
      setIsPlaying(false);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, lesson]);

  const fetchStory = async (cls, lang) => {
    setLoading(true);
    window.speechSynthesis?.cancel();
    setIsPlaying(false);

    try {
      if (!navigator.onLine) {
        const cached = await offlineStorage.getOfflineStory(lesson.lessonId, lang);
        setStory(cached || null);
        return;
      }
      const res = await generateAIStory({
        lessonId: lesson.lessonId,
        topic: lesson.title,
        studentClass: String(cls),
        language: lang
      });
      const storyData = res.data.data;
      setStory(storyData);
      if (storyData) {
        await offlineStorage.saveOfflineStory(lesson.lessonId, lang, storyData);
      }
      audioEngine.playLevelUp();
    } catch (err) {
      const cached = await offlineStorage.getOfflineStory(lesson.lessonId, lang).catch(() => null);
      setStory(cached || null);
    } finally {
      setLoading(false);
    }
  };

  const handleClassChange = (newCls) => {
    setSelectedClass(newCls);
    fetchStory(newCls, language);
  };

  const handleLanguageChange = (newLang) => {
    setLanguage(newLang);
    fetchStory(selectedClass, newLang);
  };

  const handleToggleReadAloud = () => {
    if (!story?.storyText || !window.speechSynthesis) return;

    if (isPlaying) {
      window.speechSynthesis.cancel();
      setIsPlaying(false);
    } else {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(story.storyText);
      utterance.rate = 0.9;
      utterance.lang = language === 'ta' ? 'ta-IN' : 'en-US';
      utterance.onend = () => setIsPlaying(false);
      utterance.onerror = () => setIsPlaying(false);
      window.speechSynthesis.speak(utterance);
      setIsPlaying(true);
    }
  };

  if (!isOpen || !lesson) return null;

  return (
    <div className="ai-story-overlay" onClick={onClose}>
      <div className="ai-story-modal" onClick={e => e.stopPropagation()}>
        {/* Top Header */}
        <div className="ai-story-topbar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ fontSize: '1.8rem' }}>📖</span>
            <div>
              <h3 style={{ margin: 0, color: 'var(--text-primary)' }}>AI Story Mode</h3>
              <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                {lesson.title} • Illustrated Concept Journey
              </span>
            </div>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            {/* Grade Tier Switcher */}
            <div className="ai-story-grade-tabs">
              {[
                { id: '2', label: '🐣 Class 1-3 (Cartoon)' },
                { id: '5', label: '🧭 Class 4-5 (Adventure)' },
                { id: '7', label: '🔬 Class 6-8 (Real World)' },
              ].map(tab => (
                <button
                  key={tab.id}
                  className={`story-tab-btn ${String(selectedClass) === tab.id ? 'active' : ''}`}
                  onClick={() => handleClassChange(tab.id)}
                >
                  {tab.label}
                </button>
              ))}
            </div>

            <select
              className="ai-lang-select"
              value={language}
              onChange={e => handleLanguageChange(e.target.value)}
            >
              <option value="en">🇺🇸 English</option>
              <option value="ta">🇮🇳 தமிழ்</option>
            </select>

            <button className="ai-story-close" onClick={onClose}>✕</button>
          </div>
        </div>

        {/* Story Content Area */}
        <div className="ai-story-body">
          {loading ? (
            <div className="ai-story-loader">
              <div className="spinner" />
              <p style={{ marginTop: 14, color: 'var(--text-secondary)' }}>
                ✨ Weaving an educational story for {lesson.title}...
              </p>
            </div>
          ) : story ? (
            <div className="ai-story-content">
              {/* Story Title & Characters */}
              <div className="story-hero-card">
                <h1 className="story-title">{story.title}</h1>
                <div className="story-characters">
                  <strong>Characters: </strong>
                  {story.characters?.map((c, i) => (
                    <span key={i} className="story-char-chip">{c}</span>
                  ))}
                </div>
              </div>

              {/* Read Aloud Banner */}
              <div className="story-audio-bar">
                <button
                  className={`btn ${isPlaying ? 'btn-primary' : 'btn-outline'}`}
                  style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}
                  onClick={handleToggleReadAloud}
                >
                  {isPlaying ? '⏹️ Stop Narration' : '🔊 Listen to Story'}
                </button>
                <span style={{ fontSize: '0.82rem', color: 'var(--text-secondary)' }}>
                  Interactive AI Voice Narrator
                </span>
              </div>

              {/* Main Story Text */}
              <div className="story-main-card">
                <p className="story-text">{story.storyText}</p>
              </div>

              {/* Learning Objective & Examples */}
              <div className="story-meta-grid">
                <div className="story-info-box">
                  <h4 style={{ color: 'var(--accent)', margin: '0 0 8px 0' }}>🎯 Learning Objective</h4>
                  <p style={{ margin: 0, fontSize: '0.86rem', color: 'var(--text-primary)' }}>
                    {story.learningObjective}
                  </p>
                </div>

                <div className="story-info-box">
                  <h4 style={{ color: 'var(--amber)', margin: '0 0 8px 0' }}>💡 Real-Life Examples</h4>
                  <ul style={{ margin: 0, paddingLeft: 18, fontSize: '0.86rem', color: 'var(--text-primary)' }}>
                    {story.examples?.map((ex, i) => (
                      <li key={i} style={{ marginBottom: 4 }}>{ex}</li>
                    ))}
                  </ul>
                </div>
              </div>

              {/* Moral & Summary Box */}
              <div className="story-moral-card">
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 6 }}>
                  <span style={{ fontSize: '1.3rem' }}>🌟</span>
                  <strong style={{ color: '#10b981', fontSize: '0.95rem' }}>Moral of the Story:</strong>
                  <span style={{ color: 'var(--text-primary)', fontSize: '0.9rem' }}>{story.moral}</span>
                </div>
                <div style={{ fontSize: '0.84rem', color: 'var(--text-secondary)', marginTop: 4 }}>
                  <strong>Key Takeaway: </strong> {story.summary}
                </div>
              </div>
            </div>
          ) : (
            <div style={{ textAlign: 'center', padding: 40, color: 'var(--rose)' }}>
              Could not load story. Please try again.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default AIStoryModal;
