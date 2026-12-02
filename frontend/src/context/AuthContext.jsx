import { createContext, useContext, useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { auth, setTokens, clearTokens, getAccessToken } from '../lib/api';

const AuthContext = createContext(null);

export const useAuth = () => {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
};

export const AuthProvider = ({ children, realtimeClient, initialUser = null }) => {
  const [user, setUser] = useState(initialUser);
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();
  const qc = useQueryClient();

  useEffect(() => {
    if (!initialUser) {
      const token = getAccessToken();
      const userData = localStorage.getItem('user');
      if (token && userData) {
        setUser(JSON.parse(userData));
      }
    }
  }, [initialUser]);

  const login = async (email, password, secondFactor) => {
    const data = await auth.login(email, password, secondFactor);
    setTokens(data.accessToken, data.refreshToken);
    const userData = {
      email: data.email,
      role: data.role,
      userId: data.userId,
      totpEnabled: Boolean(data.totpEnabled),
    };
    localStorage.setItem('user', JSON.stringify(userData));
    setUser(userData);
    return userData;
  };

  const logout = () => {
    const refreshTok = localStorage.getItem('refreshToken');
    
    // Clear state synchronously first
    clearTokens();
    localStorage.removeItem('user');
    localStorage.removeItem('demoLocation');
    sessionStorage.removeItem('jaanu_chat_history');
    setUser(null);

    // A3: Clear React Query cache so one user's data never shows for the next
    qc.clear();
    
    // Disconnect realtime
    if (realtimeClient?.connected) {
      realtimeClient.deactivate();
    }
    
    // Navigate immediately
    navigate('/login', { replace: true });
    
    // Fire-and-forget POST /auth/logout with timeout
    if (refreshTok) {
      const controller = new AbortController();
      const timeoutId = setTimeout(() => controller.abort(), 3000);
      
      fetch(`${import.meta.env.VITE_API_URL || (import.meta.env.DEV ? 'http://localhost:8080/api/v1' : '/api/v1')}/auth/logout`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: refreshTok }),
        signal: controller.signal
      })
        .catch(() => {}) // ignore errors
        .finally(() => clearTimeout(timeoutId));
    }
  };

  // Handle storage events from other tabs
  useEffect(() => {
    const handleStorage = (e) => {
      if (e.key === 'accessToken' && !e.newValue) {
        setUser(null);
        navigate('/login', { replace: true });
      }
    };
    window.addEventListener('storage', handleStorage);
    return () => window.removeEventListener('storage', handleStorage);
  }, [navigate]);

  return (
    <AuthContext.Provider value={{ user, loading, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
};