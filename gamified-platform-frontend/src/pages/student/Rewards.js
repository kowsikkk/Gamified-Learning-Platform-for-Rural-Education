import { useState, useEffect, useCallback } from 'react';
import {
  getProfile,
  getBadges,
  getAchievements,
  getShopItems,
  buyShopItem,
  equipShopItem,
  getDailyMissions,
  claimDailyMission,
  getWeeklyChallenges,
  claimWeeklyChallenge
} from '../../services/studentService';
import { useAuth } from '../../context/AuthContext';
import { getLevel, getLevelProgress } from '../../utils/helpers';
import { audioEngine } from '../../utils/audioEngine';
import { applyTheme } from '../../utils/themeEngine';
import { useTranslation } from '../../utils/i18n';
import AvatarDisplay from '../../components/AvatarDisplay';
import './Student.css';

const BADGE_CATALOG = [
  { name: 'Beginner',          icon: '🌱', desc: 'Complete your first quiz' },
  { name: 'Perfect Score',     icon: '💯', desc: 'Score 100% on a quiz' },
  { name: 'Learning Champion', icon: '🏆', desc: 'Complete 10 lessons' },
  { name: 'Quiz Master',       icon: '🎯', desc: 'Answer 50 questions correctly' },
  { name: 'Streak Hero',       icon: '🔥', desc: 'Login 7 days in a row' },
];

const LEVELS = [
  { level: 1, xp: '0–100',    label: 'Beginner'  },
  { level: 2, xp: '101–300',  label: 'Explorer'  },
  { level: 3, xp: '301–600',  label: 'Achiever'  },
  { level: 4, xp: '601–1000', label: 'Champion'  },
  { level: 5, xp: '1000+',    label: 'Legend'    },
];

const Rewards = () => {
  const { updateUser } = useAuth();
  const { t } = useTranslation();
  const [activeTab, setActiveTab] = useState('shop'); // 'shop' | 'achievements' | 'badges' | 'missions'
  const [profile, setProfile] = useState(null);
  const [badges, setBadges] = useState([]);
  const [achievements, setAchievements] = useState([]);
  const [shopItems, setShopItems] = useState([]);
  const [shopCategory, setShopCategory] = useState('ALL');
  const [dailyMissions, setDailyMissions] = useState([]);
  const [weeklyChallenges, setWeeklyChallenges] = useState([]);
  const [loading, setLoading] = useState(true);
  const [actionMsg, setActionMsg] = useState({ text: '', type: '' });

  const notify = (text, type = 'success') => {
    setActionMsg({ text, type });
    setTimeout(() => setActionMsg({ text: '', type: '' }), 3500);
  };

  const loadAll = useCallback(() => {
    setLoading(true);
    Promise.all([
      getProfile(),
      getBadges(),
      getAchievements(),
      getShopItems(),
      getDailyMissions(),
      getWeeklyChallenges()
    ])
      .then(([pRes, bRes, aRes, sRes, mRes, wRes]) => {
        const p = pRes.data.data;
        setProfile(p);
        updateUser(p);
        setBadges(bRes.data.data || []);
        setAchievements(aRes.data.data || []);
        setShopItems(sRes.data.data || []);
        setDailyMissions(mRes.data.data || []);
        setWeeklyChallenges(wRes.data.data || []);
      })
      .catch(console.error)
      .finally(() => setLoading(false));
  }, [updateUser]);

  useEffect(() => {
    loadAll();

    const handleProfileSync = () => {
      getProfile().then(r => setProfile(r.data.data)).catch(() => {});
    };
    window.addEventListener('profilechanged', handleProfileSync);
    return () => window.removeEventListener('profilechanged', handleProfileSync);
  }, [loadAll]);

  const handleBuyItem = async (item) => {
    try {
      const res = await buyShopItem(item.itemId);
      const updated = res.data.data;
      setProfile(updated);
      updateUser(updated);
      window.dispatchEvent(new CustomEvent('profilechanged', { detail: updated }));
      audioEngine.playCoin();
      notify(`${t('unlocked')} ${item.name}!`);
      loadAll();
    } catch (e) {
      audioEngine.playWrong();
      notify(e.response?.data?.message || 'Purchase failed', 'error');
    }
  };

  const handleEquipItem = async (item) => {
    try {
      const res = await equipShopItem(item.itemId, item.category);
      const updated = res.data.data;
      setProfile(updated);
      updateUser(updated);
      window.dispatchEvent(new CustomEvent('profilechanged', { detail: updated }));
      audioEngine.playClick();
      if (item.category === 'THEME') {
        applyTheme(item.assetValue);
      }
      notify(`${t('equipped')} ${item.name}!`);
      loadAll();
    } catch (e) {
      notify(e.response?.data?.message || 'Equip failed', 'error');
    }
  };

  const handleClaimMission = async (smId) => {
    try {
      const res = await claimDailyMission(smId);
      if (res.data.data?.success) {
        audioEngine.playLevelUp();
        notify(`+${res.data.data.xpAdded} XP & +${res.data.data.coinsAdded} Coins!`);
        loadAll();
      }
    } catch (e) {
      notify('Claim failed', 'error');
    }
  };

  const handleClaimChallenge = async (scId) => {
    try {
      const res = await claimWeeklyChallenge(scId);
      if (res.data.data?.success) {
        audioEngine.playLevelUp();
        notify(`Weekly Challenge Claimed! +${res.data.data.xpAdded} XP & +${res.data.data.coinsAdded} Coins!`);
        loadAll();
      }
    } catch (e) {
      notify('Claim failed', 'error');
    }
  };

  if (loading) return <div className="loading">{t('loading')}</div>;

  const earnedNames = badges.map(b => b.badge?.badgeName);
  const level  = profile ? getLevel(profile.xp) : 1;
  const lvlPct = profile ? getLevelProgress(profile.xp) : 0;

  const filteredShopItems = shopItems.filter(item => {
    if (shopCategory === 'ALL') return true;
    return item.category === shopCategory;
  });

  return (
    <div className="page">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <h1>🎁 {t('rewardsAndShop')}</h1>
      </div>

      {actionMsg.text && (
        <div style={{
          padding: '10px 16px', borderRadius: 8, marginBottom: 16,
          background: actionMsg.type === 'error' ? 'rgba(239, 68, 68, 0.15)' : 'rgba(16, 185, 129, 0.15)',
          color: actionMsg.type === 'error' ? '#ef4444' : '#10b981',
          border: `1px solid ${actionMsg.type === 'error' ? '#ef4444' : '#10b981'}`,
          fontWeight: 600
        }}>
          {actionMsg.text}
        </div>
      )}

      {profile && (
        <div className="card" style={{
          background: 'linear-gradient(135deg, #1a2d4a 0%, #1e3a5f 100%)',
          border: '1px solid rgba(74,144,217,0.3)',
          marginBottom: 20
        }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 16 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
              <AvatarDisplay avatar={profile.avatar || 'boy'} frame={profile.profileFrame || 'none'} size={60} />
              <div>
                <div style={{ fontSize: '0.8rem', color: 'var(--text-secondary)', textTransform: 'uppercase' }}>{t('currentRank')}</div>
                <div style={{ fontSize: '2rem', fontWeight: 700, color: 'var(--text-primary)' }}>Level {level}</div>
                <div style={{ color: 'var(--accent)', fontWeight: 600 }}>{LEVELS[level-1]?.label}</div>
              </div>
            </div>

            <div style={{ display: 'flex', gap: 24, textAlign: 'center' }}>
              <div>
                <div style={{ fontSize: '1.8rem', fontWeight: 700, color: 'var(--accent)' }}>⚡ {profile.xp}</div>
                <div style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>{t('totalXp')}</div>
              </div>
              <div>
                <div style={{ fontSize: '1.8rem', fontWeight: 700, color: 'var(--amber)' }}>🪙 {profile.coins}</div>
                <div style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>{t('availableCoins')}</div>
              </div>
              <div>
                <div style={{ fontSize: '1.8rem', fontWeight: 700, color: 'var(--green)' }}>🏅 {badges.length}</div>
                <div style={{ color: 'var(--text-muted)', fontSize: '0.82rem' }}>{t('badges')}</div>
              </div>
            </div>
          </div>

          <div style={{ marginTop: 16 }}>
            <div style={{ fontSize: '0.8rem', color: 'var(--text-secondary)', marginBottom: 6 }}>{t('levelProgress')} ({level} → {level + 1})</div>
            <div className="progress-bar-wrap">
              <div className="progress-bar-fill" style={{ width: `${lvlPct}%` }} />
            </div>
            <div style={{ textAlign: 'right', fontSize: '0.76rem', color: 'var(--text-muted)', marginTop: 4 }}>{lvlPct}%</div>
          </div>
        </div>
      )}

      {/* Tabs */}
      <div style={{ display: 'flex', gap: 8, marginBottom: 20, flexWrap: 'wrap' }}>
        <button
          className={`btn ${activeTab === 'shop' ? 'btn-primary' : 'btn-outline'}`}
          onClick={() => { audioEngine.playClick(); setActiveTab('shop'); }}
        >
          🛍️ {t('rewardShop')} &amp; {t('avatars')}
        </button>
        <button
          className={`btn ${activeTab === 'achievements' ? 'btn-primary' : 'btn-outline'}`}
          onClick={() => { audioEngine.playClick(); setActiveTab('achievements'); }}
        >
          🎯 {t('achievements')} ({achievements.filter(a => a.unlocked).length}/{achievements.length})
        </button>
        <button
          className={`btn ${activeTab === 'badges' ? 'btn-primary' : 'btn-outline'}`}
          onClick={() => { audioEngine.playClick(); setActiveTab('badges'); }}
        >
          🏅 {t('badges')}
        </button>
        <button
          className={`btn ${activeTab === 'missions' ? 'btn-primary' : 'btn-outline'}`}
          onClick={() => { audioEngine.playClick(); setActiveTab('missions'); }}
        >
          ⚡ {t('dailyMissions')} &amp; {t('weeklyChallenges')}
        </button>
      </div>

      {/* TAB 1: REWARD SHOP */}
      {activeTab === 'shop' && (
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 10 }}>
            <div>
              <h3 style={{ margin: 0 }}>🛍️ {t('rewardShop')} &amp; {t('avatars')}</h3>
              <p style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', margin: '4px 0 0 0' }}>
                Spend earned coins to unlock cool avatars, themes, profile frames, and stickers!
              </p>
            </div>
            <div style={{ fontSize: '1.2rem', fontWeight: 700, color: 'var(--amber)' }}>
              🪙 {profile?.coins || 0} {t('coins')}
            </div>
          </div>

          {/* Shop category filter buttons */}
          <div style={{ display: 'flex', gap: 8, marginBottom: 18, flexWrap: 'wrap' }}>
            {['ALL', 'AVATAR', 'THEME', 'FRAME'].map(cat => (
              <button
                key={cat}
                className={`choice-btn ${shopCategory === cat ? 'active' : ''}`}
                style={{ padding: '6px 14px', fontSize: '0.82rem', flex: 'none' }}
                onClick={() => { audioEngine.playClick(); setShopCategory(cat); }}
              >
                {cat === 'ALL' ? t('allItems') : cat === 'AVATAR' ? `👦 ${t('avatars')}` : cat === 'THEME' ? `🎨 ${t('themes')}` : `⭕ ${t('frames')}`}
              </button>
            ))}
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: 14 }}>
            {filteredShopItems.map(item => {
              // Determine if currently equipped
              let isCurrentlyEquipped = false;
              if (item.category === 'AVATAR') {
                isCurrentlyEquipped = (profile?.avatar === item.assetValue);
              } else if (item.category === 'THEME') {
                isCurrentlyEquipped = (profile?.theme === item.assetValue);
              } else if (item.category === 'FRAME') {
                isCurrentlyEquipped = (profile?.profileFrame === item.assetValue);
              } else {
                isCurrentlyEquipped = item.isEquipped;
              }

              return (
                <div
                  key={item.itemId}
                  style={{
                    background: 'var(--bg-surface)',
                    border: isCurrentlyEquipped ? '2px solid var(--accent)' : '1px solid var(--border)',
                    borderRadius: 10, padding: 16, textAlign: 'center',
                    display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8,
                    boxShadow: isCurrentlyEquipped ? '0 0 12px var(--accent-glow)' : 'none'
                  }}
                >
                  <div style={{ fontSize: '2.5rem' }}>{item.icon || '🎁'}</div>
                  <div style={{ fontWeight: 700, fontSize: '0.9rem', color: 'var(--text-primary)' }}>
                    {item.name}
                  </div>
                  <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', minHeight: 32 }}>
                    {item.description}
                  </div>

                  <div style={{ width: '100%', marginTop: 'auto', paddingTop: 8 }}>
                    {isCurrentlyEquipped ? (
                      <button className="btn" style={{ width: '100%', padding: '6px 10px', fontSize: '0.8rem', background: 'var(--accent)', color: '#fff', cursor: 'default' }} disabled>
                        ✓ {t('equipped')}
                      </button>
                    ) : item.isOwned ? (
                      <button
                        className="btn btn-outline"
                        style={{ width: '100%', padding: '6px 10px', fontSize: '0.8rem', borderColor: 'var(--accent)', color: 'var(--accent)' }}
                        onClick={() => handleEquipItem(item)}
                      >
                        {t('equip')}
                      </button>
                    ) : (
                      <button
                        className="btn btn-primary"
                        style={{ width: '100%', padding: '6px 10px', fontSize: '0.8rem' }}
                        onClick={() => handleBuyItem(item)}
                        disabled={(profile?.coins || 0) < item.priceCoins}
                      >
                        🪙 {item.priceCoins} {t('coins')}
                      </button>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* TAB 2: ACHIEVEMENTS */}
      {activeTab === 'achievements' && (
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, flexWrap: 'wrap', gap: 8 }}>
            <h3 style={{ margin: 0 }}>🎯 {t('milestoneAchievements')}</h3>
            <span style={{ fontSize: '0.85rem', color: 'var(--text-secondary)' }}>
              Achievements unlock XP, Coins, and Badges automatically!
            </span>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(min(100%, 280px), 1fr))', gap: 14 }}>
            {achievements.map(sa => {
              const a = sa.achievement;
              const isUnlocked = sa.unlocked;
              const target = a.targetValue || 1;
              const current = sa.progressValue || 0;
              const pct = isUnlocked ? 100 : Math.min(100, Math.round((current / target) * 100));

              return (
                <div
                  key={sa.id}
                  style={{
                    padding: 16, borderRadius: 10,
                    background: isUnlocked ? 'rgba(16, 185, 129, 0.08)' : 'var(--bg-surface)',
                    border: isUnlocked ? '1px solid #10b981' : '1px solid var(--border)',
                    display: 'flex', flexDirection: 'column', gap: 10
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                    <span style={{ fontSize: '2rem' }}>{a.icon || '🏆'}</span>
                    <div style={{ flex: 1 }}>
                      <div style={{ fontWeight: 700, fontSize: '0.95rem', color: isUnlocked ? '#10b981' : 'var(--text-primary)' }}>
                        {a.title} {isUnlocked && '✓'}
                      </div>
                      <div style={{ fontSize: '0.8rem', color: 'var(--text-secondary)' }}>{a.description}</div>
                    </div>
                  </div>

                  <div>
                    <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.75rem', color: 'var(--text-muted)', marginBottom: 4 }}>
                      <span>{t('levelProgress')}</span>
                      <span>{isUnlocked ? t('completed') : `${current}/${target}`}</span>
                    </div>
                    <div className="progress-bar-wrap" style={{ height: 6 }}>
                      <div className="progress-bar-fill" style={{ width: `${pct}%`, background: isUnlocked ? 'var(--green)' : 'var(--accent)' }} />
                    </div>
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '0.78rem', paddingTop: 6, borderTop: '1px solid var(--border-light)' }}>
                    <div style={{ display: 'flex', gap: 10 }}>
                      <span style={{ color: 'var(--accent)', fontWeight: 600 }}>+{a.xpReward} XP</span>
                      <span style={{ color: 'var(--amber)', fontWeight: 600 }}>+{a.coinsReward} 🪙</span>
                    </div>
                    {a.badgeReward && (
                      <span style={{ color: 'var(--rose)', fontWeight: 600 }}>🏅 {a.badgeReward}</span>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* TAB 3: BADGES */}
      {activeTab === 'badges' && (
        <>
          <div className="grid-2">
            <div className="card">
              <h3>🏅 {t('myBadges')} ({badges.length})</h3>
              {badges.length === 0 ? (
                <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem' }}>{t('noBadgesYet')}</p>
              ) : (
                badges.map(b => (
                  <div key={b.id} style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '10px 0', borderBottom: '1px solid var(--border-light)' }}>
                    <span style={{ fontSize: '1.6rem' }}>🏆</span>
                    <div>
                      <div style={{ fontWeight: 600, color: 'var(--text-primary)' }}>{b.badge?.badgeName}</div>
                      <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>{b.badge?.description}</div>
                    </div>
                  </div>
                ))
              )}
            </div>

            <div className="card">
              <h3>🎯 Badge Catalog</h3>
              {BADGE_CATALOG.map(b => (
                <div key={b.name} style={{
                  display: 'flex', alignItems: 'center', gap: 12,
                  padding: '10px 0', borderBottom: '1px solid var(--border-light)',
                  opacity: earnedNames.includes(b.name) ? 1 : 0.45,
                }}>
                  <span style={{ fontSize: '1.5rem' }}>{b.icon}</span>
                  <div style={{ flex: 1 }}>
                    <div style={{ fontWeight: 600, color: 'var(--text-primary)' }}>{b.name}</div>
                    <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>{b.desc}</div>
                  </div>
                  {earnedNames.includes(b.name) && (
                    <span style={{ color: 'var(--green)', fontWeight: 700, fontSize: '1.1rem' }}>✓</span>
                  )}
                </div>
              ))}
            </div>
          </div>

          <div className="card" style={{ marginTop: 20 }}>
            <h3>📊 {t('levelSystem')}</h3>
            <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
              {LEVELS.map(l => (
                <div key={l.level} style={{
                  flex: 1, minWidth: 110, padding: '16px 12px', borderRadius: 'var(--radius-md)', textAlign: 'center',
                  background: level === l.level ? 'linear-gradient(135deg,var(--accent),#2563eb)' : 'var(--bg-surface)',
                  border: level === l.level ? '1px solid var(--accent)' : '1px solid var(--border)',
                }}>
                  <div style={{ fontSize: '1.4rem', fontWeight: 700, color: level === l.level ? '#fff' : 'var(--accent)' }}>Lv.{l.level}</div>
                  <div style={{ fontWeight: 600, marginBottom: 4, color: level === l.level ? '#fff' : 'var(--text-primary)' }}>{l.label}</div>
                  <div style={{ fontSize: '0.78rem', color: level === l.level ? 'rgba(255,255,255,0.7)' : 'var(--text-muted)' }}>{l.xp} XP</div>
                </div>
              ))}
            </div>
          </div>
        </>
      )}

      {/* TAB 4: MISSIONS & WEEKLY CHALLENGES */}
      {activeTab === 'missions' && (
        <div className="grid-2">
          {/* Daily Missions */}
          <div className="card">
            <h3>⚡ {t('dailyMissions')}</h3>
            <p style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', marginBottom: 14 }}>
              Complete simple daily tasks to gain bonus XP &amp; Coins! ({t('resetsMidnight')})
            </p>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
              {dailyMissions.map(sm => {
                const m = sm.mission;
                const pct = Math.min(100, Math.round(((sm.currentCount || 0) / (m.targetCount || 1)) * 100));
                return (
                  <div key={sm.id} style={{ padding: 12, borderRadius: 8, background: 'var(--bg-surface)', border: '1px solid var(--border)' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span style={{ fontWeight: 600, fontSize: '0.88rem' }}>{m.icon} {m.title}</span>
                      <span style={{ fontSize: '0.78rem', color: 'var(--accent)', fontWeight: 600 }}>+{m.xpReward} XP, +{m.coinsReward} 🪙</span>
                    </div>
                    <div className="progress-bar-wrap" style={{ height: 6, margin: '8px 0' }}>
                      <div className="progress-bar-fill" style={{ width: `${pct}%`, background: sm.completed ? 'var(--green)' : 'var(--accent)' }} />
                    </div>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>{sm.currentCount || 0}/{m.targetCount}</span>
                      {sm.claimed ? (
                        <span style={{ fontSize: '0.76rem', color: 'var(--text-secondary)' }}>✓ {t('claimed')}</span>
                      ) : sm.completed ? (
                        <button className="btn btn-primary" style={{ padding: '3px 10px', fontSize: '0.75rem' }} onClick={() => handleClaimMission(sm.id)}>
                          {t('claim')}
                        </button>
                      ) : (
                        <span style={{ fontSize: '0.75rem', color: 'var(--text-secondary)' }}>{t('inProgress')}</span>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Weekly Challenges */}
          <div className="card">
            <h3>🏆 {t('weeklyChallenges')}</h3>
            <p style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', marginBottom: 14 }}>
              Big weekly goals rewarding large XP packages and exclusive badges!
            </p>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
              {weeklyChallenges.map(sc => {
                const c = sc.challenge;
                const pct = Math.min(100, Math.round(((sc.currentCount || 0) / (c.targetCount || 1)) * 100));
                return (
                  <div key={sc.id} style={{ padding: 12, borderRadius: 8, background: 'var(--bg-surface)', border: '1px solid var(--border)' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span style={{ fontWeight: 600, fontSize: '0.88rem' }}>{c.icon} {c.title}</span>
                      <span style={{ fontSize: '0.78rem', color: 'var(--amber)', fontWeight: 600 }}>+{c.xpReward} XP, +{c.coinsReward} 🪙</span>
                    </div>
                    <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)', margin: '4px 0' }}>{c.description}</div>
                    <div className="progress-bar-wrap" style={{ height: 6, margin: '8px 0' }}>
                      <div className="progress-bar-fill" style={{ width: `${pct}%`, background: sc.completed ? 'var(--green)' : 'var(--amber)' }} />
                    </div>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>{sc.currentCount || 0}/{c.targetCount}</span>
                      {sc.claimed ? (
                        <span style={{ fontSize: '0.76rem', color: 'var(--text-secondary)' }}>✓ {t('claimed')}</span>
                      ) : sc.completed ? (
                        <button className="btn btn-primary" style={{ padding: '3px 10px', fontSize: '0.75rem', background: 'var(--amber)', borderColor: 'var(--amber)' }} onClick={() => handleClaimChallenge(sc.id)}>
                          {t('claim')}
                        </button>
                      ) : (
                        <span style={{ fontSize: '0.75rem', color: 'var(--text-secondary)' }}>{t('inProgress')}</span>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default Rewards;
