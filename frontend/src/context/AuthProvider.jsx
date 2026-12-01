import React, { useState, useEffect, useCallback } from 'react';
import { AuthContext } from './AuthContext';
import { authApi } from '../services/authApi';

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [isAuthenticated, setIsAuthenticated] = useState(false);
  const [loading, setLoading] = useState(true);
  const [authError, setAuthError] = useState(null);

  const checkAuthStatus = useCallback(async () => {
    try {
      const res = await authApi.getStatus();
      if (res && res.authenticated) {
        setUser({ email: res.email, role: res.role });
        setIsAuthenticated(true);
        setAuthError(null);
      } else {
        setUser(null);
        setIsAuthenticated(false);
      }
    } catch {
      setUser(null);
      setIsAuthenticated(false);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let isCurrent = true;
    async function initAuth() {
      try {
        const res = await authApi.getStatus();
        if (isCurrent) {
          if (res && res.authenticated) {
            setUser({ email: res.email, role: res.role });
            setIsAuthenticated(true);
            setAuthError(null);
          } else {
            setUser(null);
            setIsAuthenticated(false);
          }
        }
      } catch {
        if (isCurrent) {
          setUser(null);
          setIsAuthenticated(false);
        }
      } finally {
        if (isCurrent) {
          setLoading(false);
        }
      }
    }

    initAuth();
    return () => {
      isCurrent = false;
    };
  }, []);

  const login = async (email, password) => {
    setAuthError(null);
    try {
      const res = await authApi.login(email, password);
      if (res && res.authenticated) {
        setUser({ email: res.email, role: res.role });
        setIsAuthenticated(true);
        setAuthError(null);
        return { success: true };
      }
      throw new Error(res.error || 'Authentication failed');
    } catch (err) {
      const msg = err.message || 'Invalid email or password';
      setAuthError(msg);
      return { success: false, error: msg, locked: err.data?.locked };
    }
  };

  const logout = async () => {
    try {
      await authApi.logout();
    } catch {
      // Ignored during logout
    } finally {
      setUser(null);
      setIsAuthenticated(false);
      setAuthError(null);
    }
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated,
        loading,
        authError,
        login,
        logout,
        checkAuthStatus,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}
