import React, { useState, useEffect } from 'react';
import { syncEngine } from '../utils/syncEngine';
import { offlineStorage } from '../utils/offlineStorage';
import { useTranslation } from '../utils/i18n';
import './OfflineStatusBar.css';

const OfflineStatusBar = () => {
  const { t } = useTranslation();
  const [isOnline, setIsOnline] = useState(navigator.onLine);
  const [isSyncing, setIsSyncing] = useState(false);
  const [pendingCount, setPendingCount] = useState(0);
  const [downloadedCount, setDownloadedCount] = useState(0);

  const updateStats = async () => {
    try {
      const q = await offlineStorage.getSyncQueue();
      setPendingCount(q ? q.length : 0);
      const dl = await offlineStorage.getDownloadedLessons();
      setDownloadedCount(dl ? dl.length : 0);
    } catch (e) {}
  };

  useEffect(() => {
    updateStats();

    const handleNetwork = () => {
      setIsOnline(navigator.onLine);
      updateStats();
    };

    const handleSyncStatus = (e) => {
      setIsSyncing(e.detail?.syncing || false);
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
  }, []);

  const handleManualSync = () => {
    syncEngine.syncNow();
  };

  if (isOnline && pendingCount === 0 && !isSyncing) {
    return null; // Clean when everything is normal & synced
  }

  return (
    <div className={`offline-status-bar ${!isOnline ? 'status-offline' : isSyncing ? 'status-syncing' : 'status-pending'}`}>
      <div className="status-content">
        {!isOnline ? (
          <>
            <span className="status-dot dot-offline" />
            <span>
              <strong>{t('offlineMode')}</strong> — {downloadedCount} lesson(s) cached locally.
              {pendingCount > 0 && ` (${pendingCount} ${t('pendingSync')})`}
            </span>
          </>
        ) : isSyncing ? (
          <>
            <span className="spinner-icon">🔄</span>
            <span>{t('syncing')} ({pendingCount} items remaining)...</span>
          </>
        ) : (
          <>
            <span className="status-dot dot-pending" />
            <span>
              <strong>Online</strong> — {pendingCount} {t('pendingSync')}.
            </span>
            <button className="sync-btn" onClick={handleManualSync}>
              {t('syncNow')}
            </button>
          </>
        )}
      </div>
    </div>
  );
};

export default OfflineStatusBar;
