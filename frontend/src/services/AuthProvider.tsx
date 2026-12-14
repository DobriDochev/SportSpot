import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';

import { AuthContext, type AuthContextValue } from './authContext';

import {
  clearAuthSession,
  getAuthSession,
  saveAuthSession,
} from './authSession';

import type {
  LoginResponse,
  StoredAuthSession,
} from '../types/auth';

interface AuthProviderProps {
  children: ReactNode;
}

export function AuthProvider({ children }: AuthProviderProps) {
  const [session, setSession] = useState<StoredAuthSession | null>(
    () => getAuthSession(),
  );

  const login = useCallback((response: LoginResponse) => {
    const savedSession = saveAuthSession(response);
    setSession(savedSession);
  }, []);

  const logout = useCallback(() => {
    clearAuthSession();
    setSession(null);
  }, []);

  useEffect(() => {
    if (!session) {
      return;
    }

    const remainingTime = Math.max(
      session.expiresAt - Date.now(),
      0,
    );

    // Таймерът прекратява сесията дори когато тя вече е изтекла.
    const timeoutId = window.setTimeout(logout, remainingTime);

    return () => {
      window.clearTimeout(timeoutId);
    };
  }, [session, logout]);

  const contextValue = useMemo<AuthContextValue>(
    () => ({
      session,
      account: session?.account ?? null,
      isAuthenticated: session !== null,
      login,
      logout,
    }),
    [session, login, logout],
  );

  return (
    <AuthContext.Provider value={contextValue}>
      {children}
    </AuthContext.Provider>
  );
}