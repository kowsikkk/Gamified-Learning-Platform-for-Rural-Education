import React, { useState, useEffect, useCallback } from 'react';
import { syncEngine } from '../utils/syncEngine';
import { offlineStorage } from '../utils/offlineStorage';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import { useTranslation } from '../utils/i18n';
import './OfflineStatusBar.css';

const OfflineStatusBar = () => {
  const { t } = useTranslation();
  const { isReady, isBackendBusy } = useBackendReadiness();
  const [isOnline, setIsOnline] = useState(typeof navigator !== 'undefined' ? navigator.onLine : true);
  const [isSyncing, setIsSyncing] = useState(false);
  const [pendingCount, setPendingCount] = useState(0);
  const [downloadedCount, setDownloadedCount] = useState(0);

  const updateStats = useCallback(async () => {
    try {
      const q = await offlineStorage.getSyncQueue();
      setPendingCount(q ? q.length : 0);
      const dl = await offlineStorage.getDownloadedLessons();
      setDownloadedCount(dl ? dl.length : 0);
    } catch {
      // Ignore transient IndexedDB read errors
    }
  }, []);

  useEffect(() => {
    updateStats();

    const handleNetwork = () => {
      setIsOnline(typeof navigator !== 'undefined' ? navigator.onLine : true);
      updateStats();
    };

    const handleSyncStatus = (e) => {
      setIsSyncing(Boolean(e.detail?.syncing));
      updateStats();
    };

    const handleQueueChange = () => updateStats();
    const handleLessonsChange = () => updateStats();

    window.addEventListener('online', handleNetwork);
    window.addEventListener('offline', handleNetwork);
    window.addEventListener('syncstatuschanged', handleSyncStatus);
    window.addEventListener('synccompleted', handleQueueChange);
    window.addEventListener('syncqueuechanged', handleQueueChange);
    window.addEventListener('offlinelessonschanged', handleLessonsChange);

    return () => {
      window.removeEventListener('online', handleNetwork);
      window.removeEventListener('offline', handleNetwork);
      window.removeEventListener('syncstatuschanged', handleSyncStatus);
      window.removeEventListener('synccompleted', handleQueueChange);
      window.removeEventListener('syncqueuechanged', handleQueueChange);
      window.removeEventListener('offlinelessonschanged', handleLessonsChange);
    };
  }, [updateStats]);

  const handleManualSync = () => {
    syncEngine.syncNow(false, true);
  };

  if (isOnline && pendingCount === 0 && !isSyncing) {
    return null; // Clean when everything is normal & synced
  }

  // While backend is waking up or unavailable, only show queued count without misleading "Online" sync button.
  if (isOnline && isBackendBusy && !isSyncing && pendingCount === 0) {
    return null;
  }

  const barClass = !isOnline
    ? 'status-offline'
    : isSyncing
      ? 'status-syncing'
      : isBackendBusy
        ? 'status-waiting'
        : 'status-pending';

  return (
    <div className={`offline-status-bar ${barClass}`} role="status" aria-live="polite">
      <div className="status-content">
        {!isOnline ? (
          <>
            <span className="status-dot dot-offline" aria-hidden="true" />
            <span className="status-text">
              <strong>{t('offlineMode')}</strong> — {downloadedCount} lesson(s) cached locally.
              {pendingCount > 0 && ` (${pendingCount} ${t('pendingSync')})`}
            </span>
          </>
        ) : isSyncing ? (
          <>
            <span className="spinner-icon" aria-hidden="true">🔄</span>
            <span className="status-text">{t('syncing')} ({pendingCount} items remaining)...</span>
          </>
        ) : isBackendBusy ? (
          <>
            <span className="status-dot dot-offline" aria-hidden="true" />
            <span className="status-text">
              {pendingCount} {t('pendingSync')} — saved safely until server is ready.
            </span>
          </>
        ) : (
          <>
            <span className="status-dot dot-pending" aria-hidden="true" />
            <span className="status-text">
              <strong>{t('online')}</strong> — {pendingCount} {t('pendingSync')}.
            </span>
            <button
              type="button"
              className="sync-btn"
              onClick={handleManualSync}
              disabled={!isReady}
            >
              {t('syncNow')}
            </button>
          </>
        )}
      </div>
    </div>
  );
};

export default OfflineStatusBar;
