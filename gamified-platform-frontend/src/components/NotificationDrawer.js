import React, { useState, useEffect, useCallback } from 'react';
import { getNotifications, markNotificationRead, markAllNotificationsRead } from '../services/notificationService';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import { useTranslation } from '../utils/i18n';
import './NotificationDrawer.css';

const TYPE_ICONS = {
  LEVEL_UP: '🏆',
  BADGE_EARNED: '🏅',
  ACHIEVEMENT: '🎯',
  MISSION_COMPLETED: '⚡',
  CERTIFICATE: '📜',
  PARENT_ALERT: '👨‍👩‍👧',
  STREAK: '🔥',
  STREAK_BONUS: '🎁',
  SHOP_PURCHASE: '🛍️'
};

const NotificationDrawer = ({ isOpen, onClose }) => {
  const { t } = useTranslation();
  const { isReady, isOnline, isBackendBusy } = useBackendReadiness();
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchNotifications = useCallback(async () => {
    if (!isOnline || !isReady) {
      setLoading(false);
      return;
    }
    try {
      setLoading(true);
      setError('');
      const res = await getNotifications();
      setNotifications(res.data.data || []);
    } catch (e) {
      setError('Unable to load notifications right now.');
    } finally {
      setLoading(false);
    }
  }, [isOnline, isReady]);

  useEffect(() => {
    if (isOpen) {
      fetchNotifications();
    }
  }, [isOpen, fetchNotifications]);

  const handleMarkRead = async (id) => {
    try {
      await markNotificationRead(id);
      setNotifications(prev => prev.map(n => n.id === id ? { ...n, isRead: true } : n));
      window.dispatchEvent(new Event('notificationschanged'));
    } catch (e) {}
  };

  const handleMarkAllRead = async () => {
    try {
      await markAllNotificationsRead();
      setNotifications(prev => prev.map(n => ({ ...n, isRead: true })));
      window.dispatchEvent(new Event('notificationschanged'));
    } catch (e) {}
  };

  if (!isOpen) return null;

  return (
    <div className="notif-overlay" onClick={onClose}>
      <div className="notif-drawer" onClick={e => e.stopPropagation()}>
        <div className="notif-header">
          <div className="notif-title">
            <span>🔔</span>
            <h3>{t('notifications')}</h3>
          </div>
          <div className="notif-actions">
            <button
              type="button"
              className="notif-mark-all"
              onClick={handleMarkAllRead}
              disabled={!isReady || isBackendBusy || !isOnline || notifications.length === 0}
            >
              Mark all read
            </button>
            <button type="button" className="notif-close" aria-label={t('close')} onClick={onClose}>✕</button>
          </div>
        </div>

        <div className="notif-body">
          {!isOnline ? (
            <div className="notif-empty">
              <span>📡</span>
              <p>{t('offlineMode')}</p>
            </div>
          ) : isBackendBusy ? (
            <div className="notif-empty">
              <span>⏳</span>
              <p>{t('serverWakingDisabledHint')}</p>
            </div>
          ) : error ? (
            <div className="notif-empty">
              <span>⚠️</span>
              <p>{error}</p>
            </div>
          ) : loading ? (
            <div className="notif-loading">Loading notifications...</div>
          ) : notifications.length === 0 ? (
            <div className="notif-empty">
              <span>📭</span>
              <p>No notifications yet.</p>
            </div>
          ) : (
            notifications.map(n => (
              <div
                key={n.id}
                className={`notif-item ${!n.isRead ? 'unread' : ''}`}
                onClick={() => handleMarkRead(n.id)}
              >
                <div className="notif-icon">
                  {TYPE_ICONS[n.type] || '📢'}
                </div>
                <div className="notif-info">
                  <div className="notif-item-title">
                    {n.title}
                    {!n.isRead && <span className="unread-badge" />}
                  </div>
                  <div className="notif-item-msg">{n.message}</div>
                  <div className="notif-item-time">
                    {n.createdAt ? new Date(n.createdAt).toLocaleDateString() : 'Just now'}
                  </div>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};

export default NotificationDrawer;
