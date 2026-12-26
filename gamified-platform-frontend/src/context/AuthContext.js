import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import api, { clearAuthSession } from '../services/api';
import { useBackendReadiness } from './BackendReadinessContext';

const AuthContext = createContext(null);

const getUserFromStorage = () => {
  const token = localStorage.getItem('token');
  const role  = localStorage.getItem('role');
  const name  = localStorage.getItem('name');
  const email = localStorage.getItem('userEmail');
  const avatar = localStorage.getItem('userAvatar') || 'boy';
  const profileFrame = localStorage.getItem('userProfileFrame') || 'none';
  const theme = localStorage.getItem('userTheme') || 'default';
  const xp = Number(localStorage.getItem('userXp')) || 0;
  const coins = Number(localStorage.getItem('userCoins')) || 0;
  const level = Number(localStorage.getItem('userLevel')) || 1;

  return token && role ? { token, role, name, email, avatar, profileFrame, theme, xp, coins, level } : null;
};

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(getUserFromStorage);
  const { isReady, isOnline } = useBackendReadiness();

  const updateUser = useCallback((updatedFields) => {
    if (!updatedFields) return;
    setUser(prev => {
      const merged = { ...(prev || {}), ...updatedFields };
      if (merged.name) localStorage.setItem('name', merged.name);
      if (merged.email) localStorage.setItem('userEmail', merged.email);
      if (merged.avatar) localStorage.setItem('userAvatar', merged.avatar);
      if (merged.profileFrame) localStorage.setItem('userProfileFrame', merged.profileFrame);
      if (merged.theme) localStorage.setItem('userTheme', merged.theme);
      if (merged.xp !== undefined) localStorage.setItem('userXp', String(merged.xp));
      if (merged.coins !== undefined) localStorage.setItem('userCoins', String(merged.coins));
      if (merged.level !== undefined) localStorage.setItem('userLevel', String(merged.level));
      return merged;
    });
  }, []);

  const refreshProfile = useCallback(async () => {
    const token = localStorage.getItem('token');
    const role = localStorage.getItem('role');
    if (!token || !role) return;

    try {
      if (role === 'STUDENT') {
        const res = await api.get('/student/profile');
        if (res.data?.data) {
          updateUser(res.data.data);
        }
      }
    } catch (e) {
      // Offline fallback: retain current cached session until online
    }
  }, [updateUser]);

  useEffect(() => {
    if (isReady && isOnline) {
      refreshProfile();
    }

    const handleProfileChange = (e) => {
      if (e.detail) {
        updateUser(e.detail);
      } else {
        refreshProfile();
      }
    };
    const handleAuthExpired = () => setUser(null);

    window.addEventListener('profilechanged', handleProfileChange);
    window.addEventListener('auth-expired', handleAuthExpired);
    return () => {
      window.removeEventListener('profilechanged', handleProfileChange);
      window.removeEventListener('auth-expired', handleAuthExpired);
    };
  }, [refreshProfile, updateUser, isReady, isOnline]);

  const login = (token, role, name, extraData = {}) => {
    localStorage.setItem('token', token);
    localStorage.setItem('role', role);
    localStorage.setItem('name', name || '');
    if (extraData.email) localStorage.setItem('userEmail', extraData.email.toLowerCase());
    if (extraData.avatar) localStorage.setItem('userAvatar', extraData.avatar);
    if (extraData.profileFrame) localStorage.setItem('userProfileFrame', extraData.profileFrame);
    if (extraData.theme) localStorage.setItem('userTheme', extraData.theme);

    const newUser = {
      token,
      role,
      name,
      email: (extraData.email || '').toLowerCase(),
      avatar: extraData.avatar || 'boy',
      profileFrame: extraData.profileFrame || 'none',
      theme: extraData.theme || 'default',
      xp: extraData.xp || 0,
      coins: extraData.coins || 0,
      level: extraData.level || 1,
      ...extraData
    };
    setUser(newUser);
    refreshProfile();
  };

  const logout = () => {
    // Only clear auth session keys so language, theme, audio, and reading preferences persist.
    clearAuthSession();
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ user, login, logout, updateUser, refreshProfile }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => useContext(AuthContext);
