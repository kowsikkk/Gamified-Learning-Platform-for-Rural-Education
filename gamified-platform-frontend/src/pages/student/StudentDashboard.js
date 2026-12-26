import { useState, useEffect, useCallback } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { getProfile, getBadges, getProgress } from '../../services/studentService';
import { useAuth } from '../../context/AuthContext';
import { useBackendReadiness } from '../../context/BackendReadinessContext';
import { getLevel, getLevelProgress } from '../../utils/helpers';
import { offlineStorage } from '../../utils/offlineStorage';
import { useTranslation } from '../../utils/i18n';
import AvatarDisplay from '../../components/AvatarDisplay';
import StreakWidget from '../../components/StreakWidget';
import DailyMissionsWidget from '../../components/DailyMissionsWidget';
import RecommendationsWidget from '../../components/RecommendationsWidget';
import AdaptiveLearningWidget from '../../components/AdaptiveLearningWidget';
import './Student.css';

const StudentDashboard = () => {
  const { updateUser } = useAuth();
  const { isReady, isOnline } = useBackendReadiness();
  const { t } = useTranslation();
  const [profile, setProfile] = useState(null);
  const [badges, setBadges] = useState([]);
  const [progress, setProgress] = useState([]);
  const [downloadedCount, setDownloadedCount] = useState(0);
  const [isCachedView, setIsCachedView] = useState(false);
  const [loading, setLoading] = useState(true);
  const location = useLocation();

  const loadCachedFallback = useCallback(async () => {
    const [cached, cachedProg] = await Promise.all([
      offlineStorage.getCachedProfile(localStorage.getItem('userEmail') || ''),
      offlineStorage.getCachedProgress()
    ]);
    if (cached) {
      setProfile(cached);
      updateUser(cached);
      setIsCachedView(true);
    }
    if (cachedProg && cachedProg.length > 0) {
      setProgress(cachedProg);
    }
  }, [updateUser]);

  const loadDashboardData = useCallback(() => {
    offlineStorage.getDownloadedLessons().then(l => setDownloadedCount(l.length));

    if (!isOnline || !isReady) {
      loadCachedFallback().finally(() => setLoading(false));
      return;
    }

    Promise.all([getProfile(), getBadges(), getProgress()])
      .then(([p, b, pr]) => {
        const prof = p.data.data;
        const progList = pr.data.data || [];
        setProfile(prof);
        updateUser(prof);
        setBadges(b.data.data || []);
        setProgress(progList);
        setIsCachedView(false);
        offlineStorage.cacheProfile(prof);
        offlineStorage.cacheProgress(progList);
      })
      .catch(async () => {
        await loadCachedFallback();
      })
      .finally(() => setLoading(false));
  }, [updateUser, isOnline, isReady, loadCachedFallback]);

  useEffect(() => {
    loadDashboardData();

    const handleSync = () => loadDashboardData();
    const handleProfileChange = (e) => {
      if (e.detail) setProfile(e.detail);
      else loadDashboardData();
    };
    const handleOfflineLessonsChanged = () => {
      offlineStorage.getDownloadedLessons().then(l => setDownloadedCount(l.length));
    };

    window.addEventListener('synccompleted', handleSync);
    window.addEventListener('profilechanged', handleProfileChange);
    window.addEventListener('offlinelessonschanged', handleOfflineLessonsChanged);

    return () => {
      window.removeEventListener('synccompleted', handleSync);
      window.removeEventListener('profilechanged', handleProfileChange);
      window.removeEventListener('offlinelessonschanged', handleOfflineLessonsChanged);
    };
  }, [location.key, loadDashboardData]);

  if (loading) return <div className="loading">{t('loading')}</div>;
  if (!profile) return (
    <div className="page">
      <div className="card" style={{ textAlign: 'center', padding: 32 }}>
        <h3>{isOnline ? t('backendStartingTitle') : t('offlineMode')}</h3>
        <p style={{ color: 'var(--text-secondary)', marginBottom: 16 }}>
          {t('cachedDataNotice')}
        </p>
        <div style={{ display: 'flex', justifyContent: 'center', gap: 10, flexWrap: 'wrap' }}>
          <Link to="/student/courses" className="btn btn-primary">{t('viewAllCourses')}</Link>
          <Link to="/student/history" className="btn btn-outline">{t('learningTimeline')}</Link>
        </div>
      </div>
    </div>
  );

  const level = getLevel(profile.xp);
  const lvlProgress = getLevelProgress(profile.xp);
  const completed = progress.filter(p => p.status === 'COMPLETED').length;

  return (
    <div className="page">
      {isCachedView && (
        <div className="cached-data-pill" role="status">
          💾 {t('cachedDataNotice')}
        </div>
      )}
      {/* Welcome Banner with Avatar */}
      <div className="welcome-banner" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 16 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
          <AvatarDisplay avatar={profile.avatar || 'boy'} frame={profile.profileFrame || 'none'} size={56} />
          <div>
            <h1 style={{ margin: 0 }}>{t('welcomeBack')}, {profile.name}! 👋</h1>
            <p style={{ margin: '4px 0 0 0', color: 'var(--text-secondary)' }}>{t('keepLearning')}</p>
          </div>
        </div>
        <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
          <div className="level-badge">{t('currentLevel')} {level}</div>
          <Link to="/student/rewards" className="btn btn-outline" style={{ padding: '6px 14px', fontSize: '0.82rem' }}>
            🎁 {t('rewardShop')}
          </Link>
        </div>
      </div>

      {/* Daily Streak Widget */}
      <StreakWidget onStreakUpdate={loadDashboardData} />

      {/* Key Stats Grid */}
      <div className="grid-4" style={{ marginBottom: 22 }}>
        <div className="stat-card" style={{ borderTop: '3px solid var(--accent)' }}>
          <div className="stat-value" style={{ color: 'var(--accent)' }}>⚡ {profile.xp}</div>
          <div className="stat-label">{t('totalXp')}</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--amber)' }}>
          <div className="stat-value" style={{ color: 'var(--amber)' }}>🏆 {level}</div>
          <div className="stat-label">{t('currentLevel')}</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--green)' }}>
          <div className="stat-value" style={{ color: 'var(--green)' }}>🪙 {profile.coins}</div>
          <div className="stat-label">{t('coins')}</div>
        </div>
        <div className="stat-card" style={{ borderTop: '3px solid var(--rose)' }}>
          <div className="stat-value" style={{ color: 'var(--rose)' }}>🏅 {badges.length}</div>
          <div className="stat-label">{t('badges')}</div>
        </div>
      </div>

      {/* Daily Missions */}
      <DailyMissionsWidget onClaimSuccess={loadDashboardData} />

      {/* Feature 2: AI Personalized Learning Recommendations */}
      <RecommendationsWidget />

      {/* Phase 5: Connected Adaptive Learning & Student Analytics */}
      <AdaptiveLearningWidget />

      <div className="grid-2">
        <div className="card">
          <h3>{t('levelProgress')}</h3>
          <div style={{ marginBottom: 8, fontSize: '0.88rem', color: 'var(--text-muted)' }}>
            Level {level} → Level {level + 1}
          </div>
          <div className="progress-bar-wrap">
            <div className="progress-bar-fill" style={{ width: `${lvlProgress}%` }} />
          </div>
          <div style={{ textAlign: 'right', fontSize: '0.8rem', color: 'var(--text-muted)', marginTop: 5 }}>{lvlProgress}%</div>
        </div>

        <div className="card">
          <h3>{t('quickStats')}</h3>
          <div className="quick-stat"><span>📚 {t('lessonsCompleted')}</span><strong>{completed}</strong></div>
          <div className="quick-stat"><span>💾 {t('cachedLessons')}</span><strong style={{ color: 'var(--accent)' }}>{downloadedCount}</strong></div>
          <div className="quick-stat"><span>🏫 {t('school')}</span><strong>{profile.school}</strong></div>
          <div className="quick-stat"><span>📖 {t('class')}</span><strong>{profile.studentClass}</strong></div>
        </div>
      </div>

      {/* Badges Section */}
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 style={{ margin: 0 }}>{t('myBadges')} 🏅</h3>
          <Link to="/student/rewards" style={{ color: 'var(--accent)', fontSize: '0.85rem', textDecoration: 'none' }}>
            {t('rewardShop')} →
          </Link>
        </div>
        {badges.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>{t('noBadgesYet')}</p>
        ) : (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
            {badges.map(b => (
              <span key={b.id} className="badge-chip">🏆 {b.badge?.badgeName}</span>
            ))}
          </div>
        )}
      </div>

      {/* Action shortcuts */}
      <div className="card">
        <div className="section-action-header">
          <h3 style={{ margin: 0 }}>{t('continueLearning')}</h3>
          <div className="section-action-btns">
            <Link to="/student/history" className="btn btn-outline" style={{ padding: '7px 16px', fontSize: '0.85rem' }}>
              📜 {t('learningTimeline')}
            </Link>
            <Link to="/student/courses" className="btn btn-primary" style={{ padding: '7px 16px', fontSize: '0.85rem' }}>
              {t('viewAllCourses')} →
            </Link>
          </div>
        </div>
        <div className="xp-guide">
          <div className="xp-item">✅ Complete Lesson <strong>+50 XP</strong></div>
          <div className="xp-item">🎯 Correct Answer <strong>+20 XP</strong></div>
          <div className="xp-item">📅 Daily Streak <strong>+10 XP</strong></div>
          <div className="xp-item">🎮 Educational Games <strong>+Coins</strong></div>
        </div>
      </div>
    </div>
  );
};

export default StudentDashboard;
