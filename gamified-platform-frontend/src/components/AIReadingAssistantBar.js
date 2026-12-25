import React, { useState, useEffect, useRef, useCallback } from 'react';
import { audioEngine } from '../utils/audioEngine';
import './AIReadingAssistantBar.css';

const AIReadingAssistantBar = ({ lesson, textToRead, isOpen, onClose }) => {
  const [sentences, setSentences] = useState([]);
  const [currentIdx, setCurrentIdx] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);
  const [isPaused, setIsPaused] = useState(false);
  const [speed, setSpeed] = useState(1.0);
  const [language, setLanguage] = useState('en');
  const [voices, setVoices] = useState([]);
  const [selectedVoice, setSelectedVoice] = useState('');

  const currentIdxRef = useRef(0);
  const isPlayingRef = useRef(false);
  const sentenceRefs = useRef([]);

  const storageKey = lesson?.lessonId ? `ai_reader_pos_${lesson.lessonId}` : null;

  // Split content into clean sentences
  useEffect(() => {
    const raw = textToRead || `${lesson?.title || 'Lesson'}. ${lesson?.description || 'Interactive educational lesson challenge.'} Read the lesson carefully, solve the quizzes, and collect coins to unlock special avatar rewards!`;
    const splitRegex = /([.?!।\n]+)/g;
    const rawParts = raw.split(splitRegex);
    const result = [];

    for (let i = 0; i < rawParts.length; i += 2) {
      const sentence = (rawParts[i] || '').trim() + (rawParts[i + 1] || '');
      if (sentence.trim().length > 0) {
        result.push(sentence.trim());
      }
    }
    setSentences(result);

    // Restore saved sentence position
    if (storageKey) {
      const saved = localStorage.getItem(storageKey);
      if (saved) {
        const parsed = parseInt(saved, 10);
        if (!isNaN(parsed) && parsed < result.length) {
          setCurrentIdx(parsed);
          currentIdxRef.current = parsed;
        }
      }
    }
  }, [lesson, textToRead, storageKey]);

  // Load available voices
  useEffect(() => {
    const updateVoices = () => {
      if ('speechSynthesis' in window) {
        const list = window.speechSynthesis.getVoices();
        setVoices(list);
      }
    };
    updateVoices();
    if ('speechSynthesis' in window) {
      window.speechSynthesis.onvoiceschanged = updateVoices;
    }
    return () => {
      window.speechSynthesis?.cancel();
    };
  }, []);

  // Sync ref
  useEffect(() => {
    currentIdxRef.current = currentIdx;
    if (storageKey) {
      localStorage.setItem(storageKey, String(currentIdx));
    }
    // Auto scroll to highlighted sentence
    sentenceRefs.current[currentIdx]?.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }, [currentIdx, storageKey]);

  const speakSentence = useCallback((index) => {
    if (!('speechSynthesis' in window) || index >= sentences.length) {
      setIsPlaying(false);
      isPlayingRef.current = false;
      return;
    }

    window.speechSynthesis.cancel();
    const text = sentences[index];
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.rate = speed;

    if (language === 'ta') {
      utterance.lang = 'ta-IN';
      const tamilVoice = voices.find(v => v.lang.includes('ta') || v.name.includes('Tamil'));
      if (tamilVoice) utterance.voice = tamilVoice;
    } else {
      utterance.lang = 'en-US';
      if (selectedVoice) {
        const matched = voices.find(v => v.name === selectedVoice);
        if (matched) utterance.voice = matched;
      }
    }

    utterance.onend = () => {
      if (isPlayingRef.current) {
        const next = index + 1;
        if (next < sentences.length) {
          setCurrentIdx(next);
          speakSentence(next);
        } else {
          setIsPlaying(false);
          isPlayingRef.current = false;
          setIsPaused(false);
          audioEngine.playLevelUp();
        }
      }
    };

    utterance.onerror = (e) => {
      if (e.error !== 'interrupted' && e.error !== 'canceled') {
        setIsPlaying(false);
        isPlayingRef.current = false;
      }
    };

    window.speechSynthesis.speak(utterance);
  }, [sentences, speed, language, voices, selectedVoice]);

  const handlePlay = () => {
    if (isPaused) {
      window.speechSynthesis.resume();
      setIsPaused(false);
      setIsPlaying(true);
      isPlayingRef.current = true;
    } else {
      setIsPlaying(true);
      isPlayingRef.current = true;
      setIsPaused(false);
      speakSentence(currentIdxRef.current);
    }
    audioEngine.playClick();
  };

  const handlePause = () => {
    window.speechSynthesis.pause();
    setIsPaused(true);
    setIsPlaying(false);
    isPlayingRef.current = false;
    audioEngine.playClick();
  };

  const handleStop = () => {
    window.speechSynthesis.cancel();
    setIsPlaying(false);
    isPlayingRef.current = false;
    setIsPaused(false);
    setCurrentIdx(0);
    if (storageKey) localStorage.removeItem(storageKey);
    audioEngine.playClick();
  };

  const handleSentenceClick = (idx) => {
    setCurrentIdx(idx);
    currentIdxRef.current = idx;
    if (isPlaying) {
      speakSentence(idx);
    }
  };

  // Ensure speech stops cleanly whenever the modal closes or component unmounts
  useEffect(() => {
    if (!isOpen) {
      window.speechSynthesis?.cancel();
      setIsPlaying(false);
      isPlayingRef.current = false;
      setIsPaused(false);
    }
    return () => {
      window.speechSynthesis?.cancel();
      isPlayingRef.current = false;
    };
  }, [isOpen]);

  const hasTamilVoice = voices.some(v => v.lang?.toLowerCase().includes('ta') || v.name?.toLowerCase().includes('tamil'));
  const speechSupported = typeof window !== 'undefined' && 'speechSynthesis' in window;
  const activeVoiceObj = language === 'ta'
    ? voices.find(v => v.lang?.toLowerCase().includes('ta') || v.name?.toLowerCase().includes('tamil'))
    : voices.find(v => v.name === selectedVoice) || voices.find(v => v.lang?.startsWith('en'));

  if (!isOpen || !lesson) return null;

  const progressPct = sentences.length > 0 ? Math.round(((currentIdx + 1) / sentences.length) * 100) : 0;

  return (
    <div className="ai-reader-overlay" onClick={onClose}>
      <div className="ai-reader-modal" onClick={e => e.stopPropagation()}>
        {/* Top Header */}
        <div className="ai-reader-topbar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ fontSize: '1.6rem' }}>🔊</span>
            <div>
              <h3 style={{ margin: 0, color: 'var(--text-primary)' }}>AI Reading Assistant</h3>
              <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                {lesson.title} • Live Sentence Highlighting &amp; Speech
              </span>
            </div>
          </div>
          <button className="ai-reader-close" onClick={onClose}>✕</button>
        </div>

        {/* Progress Bar */}
        <div className="ai-reader-progress-track">
          <div className="ai-reader-progress-fill" style={{ width: `${progressPct}%` }} />
        </div>

        {!speechSupported && (
          <div style={{ background: 'rgba(239, 68, 68, 0.12)', color: '#ef4444', padding: '8px 16px', fontSize: '0.82rem' }}>
            ⚠️ Speech synthesis is not supported in this browser. You can still read the highlighted sentences below.
          </div>
        )}
        {speechSupported && language === 'ta' && !hasTamilVoice && (
          <div style={{ background: 'rgba(245, 158, 11, 0.12)', color: '#d97706', padding: '8px 16px', fontSize: '0.82rem' }}>
            ⚠️ No Tamil voice is installed on this device. Install a Tamil TTS voice in OS settings or switch to English narration.
          </div>
        )}
        {speechSupported && activeVoiceObj && activeVoiceObj.localService === false && (
          <div style={{ background: 'rgba(59, 130, 246, 0.12)', color: '#2563eb', padding: '6px 16px', fontSize: '0.78rem' }}>
            🌐 Selected voice ({activeVoiceObj.name}) may require an active internet connection.
          </div>
        )}

        {/* Text Container with Highlighted Sentence */}
        <div className="ai-reader-body">
          <div className="ai-sentences-box">
            {sentences.map((sent, idx) => {
              const isCurrent = idx === currentIdx;
              return (
                <span
                  key={idx}
                  ref={el => (sentenceRefs.current[idx] = el)}
                  className={`ai-sentence-span ${isCurrent ? 'highlighted-active' : ''} ${idx < currentIdx ? 'sentence-completed' : ''}`}
                  onClick={() => handleSentenceClick(idx)}
                >
                  {sent}{' '}
                </span>
              );
            })}
          </div>
        </div>

        {/* Floating Interactive Controls Bar */}
        <div className="ai-reader-controls">
          <div className="ai-controls-left">
            {!isPlaying ? (
              <button className="btn btn-primary ctrl-btn" onClick={handlePlay}>
                ▶️ {isPaused ? 'Resume' : 'Play'}
              </button>
            ) : (
              <button className="btn btn-outline ctrl-btn" onClick={handlePause}>
                ⏸️ Pause
              </button>
            )}

            <button className="btn btn-outline ctrl-btn" onClick={handleStop} title="Stop and reset">
              ⏹️ Stop
            </button>

            <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
              Sentence {currentIdx + 1}/{sentences.length}
            </span>
          </div>

          <div className="ai-controls-right">
            {/* Speed Selector */}
            <div className="ai-ctrl-group">
              <label>Speed:</label>
              <select
                value={speed}
                onChange={e => setSpeed(parseFloat(e.target.value))}
                className="ai-ctrl-select"
              >
                <option value="0.75">0.75x (Slow)</option>
                <option value="1.0">1.0x (Normal)</option>
                <option value="1.25">1.25x (Fast)</option>
                <option value="1.5">1.5x (Speed)</option>
              </select>
            </div>

            {/* Language Selector */}
            <div className="ai-ctrl-group">
              <label>Lang:</label>
              <select
                value={language}
                onChange={e => setLanguage(e.target.value)}
                className="ai-ctrl-select"
              >
                <option value="en">🇺🇸 English</option>
                <option value="ta">🇮🇳 தமிழ்</option>
              </select>
            </div>

            {/* Voice Selector */}
            {voices.length > 0 && language === 'en' && (
              <div className="ai-ctrl-group">
                <label>Voice:</label>
                <select
                  value={selectedVoice}
                  onChange={e => setSelectedVoice(e.target.value)}
                  className="ai-ctrl-select"
                  style={{ maxWidth: 120 }}
                >
                  <option value="">Default</option>
                  {voices.filter(v => v.lang.startsWith('en')).slice(0, 5).map(v => (
                    <option key={v.name} value={v.name}>{v.name.slice(0, 15)}</option>
                  ))}
                </select>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};

export default AIReadingAssistantBar;
