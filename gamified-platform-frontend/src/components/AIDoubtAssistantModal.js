import React, { useState, useEffect, useRef } from 'react';
import { askAIChat, getChatHistory } from '../services/aiService';
import { offlineStorage } from '../utils/offlineStorage';
import { answerDoubtOffline } from '../utils/offlineDoubtAssistant';
import { audioEngine } from '../utils/audioEngine';
import './AIDoubtAssistantModal.css';

const QUICK_PROMPTS = {
  en: [
    '✨ Explain this in simple words',
    '🍎 Give an everyday village example',
    '🔍 Why is this concept important?',
    '💡 Tell me a fun memory trick'
  ],
  ta: [
    '✨ இதை எளிய வார்த்தைகளில் விளக்குங்கள்',
    '🍎 ஒரு கிராமப்புற உதாரணம் கொடுங்கள்',
    '🔍 இந்தக் கருத்து ஏன் முக்கியம்?',
    '💡 நினைவில் வைக்க எளிய வழி சொல்லுங்கள்'
  ]
};

const getProviderBadge = (msg) => {
  if (!msg.provider) return null;
  if (msg.provider === 'OfflineLocalRetrieval') {
    return { label: 'Offline Local Retrieval (No Internet)', cls: 'badge-fallback', icon: '📴' };
  }
  if (msg.provider === 'ContextGuard' || msg.contextGrounded === false) {
    return { label: 'Lesson Context Guard', cls: 'badge-guard', icon: '🛡️' };
  }
  if (msg.fallbackUsed || msg.provider === 'RuleBasedEducationalAI') {
    return { label: 'Rule-Based Fallback', cls: 'badge-fallback', icon: '⚙️' };
  }
  return { label: 'Google Gemini AI', cls: 'badge-gemini', icon: '✨' };
};

const AIDoubtAssistantModal = ({ lesson, currentQuestions = [], isOpen, onClose, studentClass = '5' }) => {
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [language, setLanguage] = useState('en');
  const chatEndRef = useRef(null);

  const effectiveClass = lesson?.course?.grade || studentClass || '5';
  const isTamil = language === 'ta';

  useEffect(() => {
    if (isOpen && lesson?.lessonId) {
      setErrorMsg('');
      getChatHistory(lesson.lessonId)
        .then(res => {
          const history = res.data?.data || [];
          if (history.length > 0) {
            const formatted = [];
            history.forEach(item => {
              formatted.push({ sender: 'user', text: item.question });
              formatted.push({ sender: 'ai', text: item.answer, tips: [] });
            });
            setMessages(formatted);
          } else {
            setMessages([{
              sender: 'ai',
              text: isTamil
                ? `வணக்கம்! 👋 "${lesson.title}" பாடத்திற்கான வித்யாபாட் AI உதவியாளர் தயார். இந்தப் பாடம் குறித்த எந்த சந்தேகத்தையும் கேளுங்கள்!`
                : `Hello! 👋 I am Vidyabot, your AI tutor for "${lesson.title}". Ask any question about this lesson!`,
              tips: [isTamil ? 'கீழே உள்ள விரைவு கேள்விகளையும் பயன்படுத்தலாம்!' : 'You can type a question or tap a quick suggestion below!']
            }]);
          }
        })
        .catch(() => {
          setMessages([{
            sender: 'ai',
            text: `Hello! 👋 I am Vidyabot for "${lesson.title}". Ask me any doubt about this lesson!`,
            tips: []
          }]);
        });
    }
  }, [isOpen, lesson, isTamil]);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, loading]);

  if (!isOpen || !lesson) return null;

  const handleSend = async (customText) => {
    const questionText = (customText || input).trim();
    if (!questionText || loading) return;

    audioEngine.playClick();
    setErrorMsg('');
    setMessages(prev => [...prev, { sender: 'user', text: questionText }]);
    if (!customText) setInput('');
    setLoading(true);

    try {
      const qList = Array.isArray(currentQuestions)
        ? currentQuestions.map(q => (typeof q === 'string' ? q : q.question || ''))
        : [];

      const payload = {
        lessonId: lesson.lessonId,
        question: questionText,
        studentClass: String(effectiveClass),
        subject: lesson.course?.title || 'General',
        chapter: lesson.title,
        currentTask: lesson.description,
        gameType: lesson.gameType,
        currentQuestions: qList,
        language
      };

      if (!navigator.onLine) {
        const bundle = await offlineStorage.getDownloadedLesson(lesson.lessonId);
        const offlineRes = answerDoubtOffline(bundle, questionText, language);
        audioEngine.playCoin();
        setMessages(prev => [
          ...prev,
          {
            sender: 'ai',
            text: offlineRes.answer,
            tips: offlineRes.relatedTips || [],
            provider: offlineRes.provider,
            fallbackUsed: false,
            contextGrounded: offlineRes.contextGrounded,
            embeddingProvider: offlineRes.embeddingProvider,
            matchedPassages: offlineRes.matchedPassages || []
          }
        ]);
        return;
      }

      const res = await askAIChat(payload);
      const aiData = res.data?.data;
      if (!aiData || !aiData.answer) {
        throw new Error('Empty response received from AI Doubt Assistant.');
      }

      audioEngine.playCoin();
      setMessages(prev => [
        ...prev,
        {
          sender: 'ai',
          text: aiData.answer,
          tips: aiData.relatedTips || [],
          provider: aiData.provider,
          fallbackUsed: aiData.fallbackUsed,
          fallbackReason: aiData.fallbackReason,
          contextGrounded: aiData.contextGrounded,
          embeddingProvider: aiData.embeddingProvider,
          retrievalMode: aiData.retrievalMode,
          matchedPassages: aiData.matchedPassages || []
        }
      ]);
    } catch (err) {
      // Transparent offline fallback ONLY if a downloaded bundle exists
      const bundle = await offlineStorage.getDownloadedLesson(lesson.lessonId).catch(() => null);
      if (bundle) {
        const offlineRes = answerDoubtOffline(bundle, questionText, language);
        setMessages(prev => [
          ...prev,
          {
            sender: 'ai',
            text: offlineRes.answer,
            tips: offlineRes.relatedTips || [],
            provider: offlineRes.provider,
            fallbackUsed: false,
            contextGrounded: offlineRes.contextGrounded,
            embeddingProvider: offlineRes.embeddingProvider,
            matchedPassages: offlineRes.matchedPassages || []
          }
        ]);
        setErrorMsg(
          isTamil
            ? 'ஆன்லைன் AI கிடைக்கவில்லை. பதிவிறக்கப்பட்ட பாடக் குறிப்புகளிலிருந்து ஆஃப்லைன் பதில் காட்டப்படுகிறது.'
            : 'Online AI is unreachable. Showing local offline retrieval from downloaded lesson notes.'
        );
      } else {
        const serverMsg = err.response?.data?.message || err.message;
        setErrorMsg(
          isTamil
            ? `AI சேவையைத் தொடர்புகொள்ள முடியவில்லை: ${serverMsg || 'இணைய இணைப்பைச் சரிபார்க்கவும்.'}`
            : `Could not reach the AI Doubt Assistant: ${serverMsg || 'Please check your connection and try again.'}`
        );
      }
    } finally {
      setLoading(false);
    }
  };

  const quickList = isTamil ? QUICK_PROMPTS.ta : QUICK_PROMPTS.en;

  return (
    <div className="ai-chat-overlay" onClick={onClose}>
      <div className="ai-chat-modal" onClick={e => e.stopPropagation()}>
        {/* Header */}
        <div className="ai-chat-header">
          <div className="ai-header-left">
            <div className="ai-avatar-badge">🤖</div>
            <div>
              <h3 className="ai-title">Vidyabot • {isTamil ? 'AI சந்தேக உதவியாளர்' : 'AI Doubt Assistant'}</h3>
              <div className="ai-subtitle">
                <span>📖 {lesson.title}</span> • <span>Class {effectiveClass}</span>
              </div>
            </div>
          </div>
          <div className="ai-header-actions">
            <select
              className="ai-lang-select"
              value={language}
              onChange={e => setLanguage(e.target.value)}
              title="Select Language"
              aria-label="Language"
            >
              <option value="en">🇺🇸 English</option>
              <option value="ta">🇮🇳 தமிழ் (Tamil)</option>
            </select>
            <button className="ai-close-btn" onClick={onClose} aria-label="Close">✕</button>
          </div>
        </div>

        {/* Chat Body */}
        <div className="ai-chat-body">
          {messages.map((m, idx) => {
            const badge = m.sender === 'ai' ? getProviderBadge(m) : null;
            return (
              <div key={idx} className={`ai-message-row ${m.sender === 'user' ? 'user-row' : 'ai-row'}`}>
                {m.sender === 'ai' && <div className="ai-msg-avatar">🤖</div>}
                <div className={`ai-bubble ${m.sender === 'user' ? 'user-bubble' : 'ai-bubble-box'}`}>
                  {badge && (
                    <div className="ai-meta-badges">
                      <span className={`ai-status-pill ${badge.cls}`}>
                        {badge.icon} {badge.label}
                      </span>
                      {m.retrievalMode === 'SEMANTIC_EMBEDDING' && (
                        <span className="ai-status-pill badge-grounded">
                          🧭 {isTamil ? 'பொருள் தேடல் (Semantic)' : 'Semantic Embedding'}
                        </span>
                      )}
                      {m.retrievalMode === 'LOCAL_TFIDF_LEXICAL' && (
                        <span className="ai-status-pill badge-fallback">
                          🔎 {isTamil ? 'உள்ளூர் TF-IDF தேடல்' : 'Local Lexical TF-IDF'}
                        </span>
                      )}
                      {m.contextGrounded === true && (
                        <span className="ai-status-pill badge-grounded">
                          📚 {isTamil ? 'பாட அடிப்படையில்' : 'Grounded in Lesson'}
                        </span>
                      )}
                      {m.contextGrounded === false && m.provider === 'ContextGuard' && (
                        <span className="ai-status-pill badge-nocontext">
                          ⚠️ {isTamil ? 'பாடத்திற்கு வெளியே' : 'Outside Lesson Context'}
                        </span>
                      )}
                    </div>
                  )}

                  {m.fallbackUsed && m.fallbackReason && (
                    <div style={{ fontSize: '0.72rem', color: '#f59e0b', marginBottom: 6 }}>
                      ⚠️ Fallback reason: {m.fallbackReason}
                    </div>
                  )}

                  <p className="ai-bubble-text">{m.text}</p>

                  {m.matchedPassages && m.matchedPassages.length > 0 && (
                    <details className="ai-context-details">
                      <summary>
                        🔍 {isTamil ? `பொருந்திய பாடப் பகுதிகள் (${m.matchedPassages.length})` : `Relevant Lesson Context (${m.matchedPassages.length})`}
                      </summary>
                      <div className="ai-context-list">
                        {m.matchedPassages.map((p, pIdx) => (
                          <div key={pIdx} className="ai-context-item">
                            <div className="ai-context-meta">
                              <span>{p.source}</span>
                              <span>{Math.round((p.similarity || 0) * 100)}% match</span>
                            </div>
                            <p className="ai-context-snippet">{p.snippet}</p>
                          </div>
                        ))}
                      </div>
                    </details>
                  )}

                  {m.tips && m.tips.length > 0 && (
                    <div className="ai-bubble-tips">
                      {m.tips.map((tip, i) => (
                        <div key={i} className="ai-tip-item">💡 {tip}</div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            );
          })}

          {loading && (
            <div className="ai-message-row ai-row">
              <div className="ai-msg-avatar">🤖</div>
              <div className="ai-bubble ai-bubble-box ai-thinking">
                <span className="dot" />
                <span className="dot" />
                <span className="dot" />
                <span style={{ marginLeft: 8, fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                  {isTamil ? 'வித்யாபாட் சிந்திக்கிறது...' : 'Searching lesson context & thinking...'}
                </span>
              </div>
            </div>
          )}

          {errorMsg && (
            <div className="ai-error-banner" role="alert">
              ⚠️ {errorMsg}
            </div>
          )}

          <div ref={chatEndRef} />
        </div>

        {/* Quick Suggestions */}
        <div className="ai-quick-prompts">
          {quickList.map((p, i) => (
            <button
              key={i}
              type="button"
              className="ai-quick-btn"
              onClick={() => handleSend(p)}
              disabled={loading}
            >
              {p}
            </button>
          ))}
        </div>

        {/* Input Footer */}
        <form
          className="ai-chat-input-form"
          onSubmit={e => {
            e.preventDefault();
            handleSend();
          }}
        >
          <input
            type="text"
            className="ai-input"
            placeholder={
              isTamil
                ? 'உங்கள் சந்தேகத்தை இங்கே தட்டச்சு செய்யவும்...'
                : `Ask a doubt about "${lesson.title}"...`
            }
            value={input}
            onChange={e => setInput(e.target.value)}
            disabled={loading}
          />
          <button type="submit" className="ai-send-btn" disabled={loading || !input.trim()}>
            {isTamil ? 'அனுப்பு 🚀' : 'Send 🚀'}
          </button>
        </form>
      </div>
    </div>
  );
};

export default AIDoubtAssistantModal;
