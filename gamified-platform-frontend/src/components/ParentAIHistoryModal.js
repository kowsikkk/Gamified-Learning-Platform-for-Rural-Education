import React, { useState, useEffect } from 'react';
import { getStudentChatHistory, getRecommendationsByStudentId } from '../services/aiService';
import './ParentAIHistoryModal.css';

const ParentAIHistoryModal = ({ student, isOpen, onClose }) => {
  const [activeTab, setActiveTab] = useState('chat'); // 'chat' or 'recommendations'
  const [chatHistory, setChatHistory] = useState([]);
  const [recommendations, setRecommendations] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (isOpen && student?.studentId) {
      setLoading(true);
      Promise.all([
        getStudentChatHistory(student.studentId),
        getRecommendationsByStudentId(student.studentId)
      ])
        .then(([cRes, rRes]) => {
          setChatHistory(cRes.data.data || []);
          setRecommendations(rRes.data.data || []);
        })
        .catch(console.error)
        .finally(() => setLoading(false));
    }
  }, [isOpen, student]);

  if (!isOpen || !student) return null;

  return (
    <div className="parent-ai-overlay" onClick={onClose}>
      <div className="parent-ai-modal" onClick={e => e.stopPropagation()}>
        {/* Top Header */}
        <div className="parent-ai-topbar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ fontSize: '1.8rem' }}>🤖</span>
            <div>
              <h3 style={{ margin: 0, color: 'var(--text-primary)' }}>AI Learning Oversight</h3>
              <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                {student.name}'s Doubts, Curiosity &amp; AI Recommendations
              </span>
            </div>
          </div>
          <button className="parent-ai-close" onClick={onClose}>✕</button>
        </div>

        {/* Navigation Tabs */}
        <div className="parent-ai-tabs">
          <button
            className={`parent-tab-btn ${activeTab === 'chat' ? 'active' : ''}`}
            onClick={() => setActiveTab('chat')}
          >
            💬 AI Doubts Asked ({chatHistory.length})
          </button>
          <button
            className={`parent-tab-btn ${activeTab === 'recommendations' ? 'active' : ''}`}
            onClick={() => setActiveTab('recommendations')}
          >
            ✨ Personalized Recommendations ({recommendations.length})
          </button>
        </div>

        {/* Content Body */}
        <div className="parent-ai-body">
          {loading ? (
            <div style={{ textAlign: 'center', padding: 40, color: 'var(--text-muted)' }}>
              Loading AI learning records...
            </div>
          ) : activeTab === 'chat' ? (
            chatHistory.length === 0 ? (
              <div style={{ textAlign: 'center', padding: 40, color: 'var(--text-muted)' }}>
                {student.name} has not asked any AI doubts yet. Encourage them to use Vidyabot when stuck!
              </div>
            ) : (
              <div className="parent-chat-list">
                {chatHistory.map((item) => (
                  <div key={item.id} className="parent-chat-card">
                    <div className="parent-chat-meta">
                      <span className="parent-chat-subj">
                        📖 {item.subject || 'Lesson'} {item.chapter ? `• ${item.chapter}` : ''}
                      </span>
                      <span className="parent-chat-time">
                        {new Date(item.createdAt).toLocaleString()}
                      </span>
                    </div>

                    <div className="parent-chat-q">
                      <strong>❓ Question:</strong> {item.question}
                    </div>

                    <div className="parent-chat-a">
                      <strong>🤖 Vidyabot Answer:</strong> {item.answer}
                    </div>
                  </div>
                ))}
              </div>
            )
          ) : (
            recommendations.length === 0 ? (
              <div style={{ textAlign: 'center', padding: 40, color: 'var(--text-muted)' }}>
                No active recommendations. Recommendations generate automatically after quizzes.
              </div>
            ) : (
              <div className="parent-rec-list">
                {recommendations.map((rec) => (
                  <div key={rec.id} className="parent-rec-card">
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                      <span className="badge-chip" style={{ color: 'var(--accent)', fontSize: '0.75rem' }}>
                        {rec.recommendationType?.replace(/_/g, ' ')}
                      </span>
                      <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                        Priority: {rec.priority}
                      </span>
                    </div>
                    <h4 style={{ margin: '0 0 6px 0', color: 'var(--text-primary)' }}>
                      {rec.title || rec.lesson?.title}
                    </h4>
                    <p style={{ margin: 0, fontSize: '0.84rem', color: 'var(--text-secondary)' }}>
                      {rec.reason}
                    </p>
                  </div>
                ))}
              </div>
            )
          )}
        </div>
      </div>
    </div>
  );
};

export default ParentAIHistoryModal;
