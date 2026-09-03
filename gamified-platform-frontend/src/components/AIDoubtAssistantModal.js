import React, { useState, useEffect, useRef } from 'react';
import { askAIChat, getChatHistory } from '../services/aiService';
import { audioEngine } from '../utils/audioEngine';
import './AIDoubtAssistantModal.css';

const QUICK_PROMPTS = [
  '✨ Explain this in simple words',
  '🍎 Give an everyday village example',
  '🔍 Why is this concept important?',
  '🗣️ Explain in Tamil (தமிழில் கூறுங்கள்)',
  '💡 Tell me a fun memory trick'
];

const AIDoubtAssistantModal = ({ lesson, currentQuestions = [], isOpen, onClose, studentClass = '5' }) => {
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [language, setLanguage] = useState('en');
  const chatEndRef = useRef(null);

  useEffect(() => {
    if (isOpen && lesson?.lessonId) {
      // Load previous chat history for this lesson
      getChatHistory(lesson.lessonId)
        .then(res => {
          const history = res.data.data || [];
          if (history.length > 0) {
            const formatted = [];
            history.forEach(item => {
              formatted.push({ sender: 'user', text: item.question });
              formatted.push({ sender: 'ai', text: item.answer, tips: [] });
            });
            setMessages(formatted);
          } else {
            // Default friendly greeting
            setMessages([{
              sender: 'ai',
              text: `Hello! 👋 I am your Vidyabot AI tutor for "${lesson.title}". What doubt or question do you have today? Ask anything!`,
              tips: ['You can type or click quick suggestions below!']
            }]);
          }
        })
        .catch(() => {
          setMessages([{
            sender: 'ai',
            text: `Hello! 👋 I am your Vidyabot AI tutor for "${lesson.title}". Ask me any doubt about this lesson!`,
            tips: []
          }]);
        });
    }
  }, [isOpen, lesson]);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, loading]);

  if (!isOpen || !lesson) return null;

  const handleSend = async (customText) => {
    const questionText = customText || input;
    if (!questionText.trim() || loading) return;

    audioEngine.playClick();
    const userMsg = { sender: 'user', text: questionText };
    setMessages(prev => [...prev, userMsg]);
    if (!customText) setInput('');
    setLoading(true);

    try {
      const qList = Array.isArray(currentQuestions) 
        ? currentQuestions.map(q => typeof q === 'string' ? q : q.question || '')
        : [];

      const payload = {
        lessonId: lesson.lessonId,
        question: questionText,
        studentClass: String(studentClass),
        subject: lesson.course?.title || 'Science & Mathematics',
        chapter: lesson.title,
        currentTask: lesson.description,
        gameType: lesson.gameType,
        currentQuestions: qList,
        language: language
      };

      const res = await askAIChat(payload);
      const aiData = res.data.data;
      audioEngine.playCoin();

      setMessages(prev => [
        ...prev,
        {
          sender: 'ai',
          text: aiData.answer,
          tips: aiData.relatedTips || []
        }
      ]);
    } catch (err) {
      setMessages(prev => [
        ...prev,
        {
          sender: 'ai',
          text: 'Oops! I had trouble connecting. Here is a simple tip: Re-read the question carefully and try breaking it into small parts! ⭐',
          tips: []
        }
      ]);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="ai-chat-overlay" onClick={onClose}>
      <div className="ai-chat-modal" onClick={e => e.stopPropagation()}>
        {/* Header */}
        <div className="ai-chat-header">
          <div className="ai-header-left">
            <div className="ai-avatar-badge">🤖</div>
            <div>
              <h3 className="ai-title">Vidyabot • AI Doubt Assistant</h3>
              <div className="ai-subtitle">
                <span>📖 {lesson.title}</span> • <span>Class {studentClass}</span>
              </div>
            </div>
          </div>
          <div className="ai-header-actions">
            <select
              className="ai-lang-select"
              value={language}
              onChange={e => setLanguage(e.target.value)}
              title="Select Language"
            >
              <option value="en">🇺🇸 English</option>
              <option value="ta">🇮🇳 தமிழ் (Tamil)</option>
            </select>
            <button className="ai-close-btn" onClick={onClose}>✕</button>
          </div>
        </div>

        {/* Chat Body */}
        <div className="ai-chat-body">
          {messages.map((m, idx) => (
            <div key={idx} className={`ai-message-row ${m.sender === 'user' ? 'user-row' : 'ai-row'}`}>
              {m.sender === 'ai' && <div className="ai-msg-avatar">🤖</div>}
              <div className={`ai-bubble ${m.sender === 'user' ? 'user-bubble' : 'ai-bubble-box'}`}>
                <p className="ai-bubble-text">{m.text}</p>
                {m.tips && m.tips.length > 0 && (
                  <div className="ai-bubble-tips">
                    {m.tips.map((tip, i) => (
                      <div key={i} className="ai-tip-item">💡 {tip}</div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          ))}

          {loading && (
            <div className="ai-message-row ai-row">
              <div className="ai-msg-avatar">🤖</div>
              <div className="ai-bubble ai-bubble-box ai-thinking">
                <span className="dot" />
                <span className="dot" />
                <span className="dot" />
                <span style={{ marginLeft: 8, fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                  Vidyabot is thinking...
                </span>
              </div>
            </div>
          )}
          <div ref={chatEndRef} />
        </div>

        {/* Quick Suggestions */}
        <div className="ai-quick-prompts">
          {QUICK_PROMPTS.map((p, i) => (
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
            placeholder="Type your doubt here (e.g., 'What is Photosynthesis?')..."
            value={input}
            onChange={e => setInput(e.target.value)}
            disabled={loading}
          />
          <button type="submit" className="ai-send-btn" disabled={loading || !input.trim()}>
            Send 🚀
          </button>
        </form>
      </div>
    </div>
  );
};

export default AIDoubtAssistantModal;
