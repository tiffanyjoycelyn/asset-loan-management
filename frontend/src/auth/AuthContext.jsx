import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { App } from 'antd';
import { authApi } from '../api/endpoints.js';
import { ensureCsrfToken, setUnauthorizedHandler } from '../api/client.js';

const AuthContext = createContext(null);

/**
 * Menyimpan data user yang sedang login (hanya di memori). Sumber kebenaran tetap di server:
 * saat halaman dimuat, status login dicek ulang lewat GET /api/auth/me.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [initializing, setInitializing] = useState(true);
  const userRef = useRef(null);
  const navigate = useNavigate();
  const { message } = App.useApp();

  const updateUser = useCallback((next) => {
    userRef.current = next;
    setUser(next);
  }, []);

  useEffect(() => {
    let active = true;
    (async () => {
      await ensureCsrfToken();
      try {
        const me = await authApi.me();
        if (active) updateUser(me);
      } catch {
        if (active) updateUser(null);
      } finally {
        if (active) setInitializing(false);
      }
    })();
    return () => {
      active = false;
    };
  }, [updateUser]);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      if (userRef.current) {
        message.warning('Sesi Anda telah berakhir. Silakan login kembali.');
      }
      updateUser(null);
      navigate('/login', { replace: true });
    });
    return () => setUnauthorizedHandler(null);
  }, [message, navigate, updateUser]);

  const login = useCallback(
    async (username, password) => {
      const loggedIn = await authApi.login(username, password);
      updateUser(loggedIn);
      return loggedIn;
    },
    [updateUser],
  );

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      // tetap keluar di sisi klien walaupun server tidak merespons
    } finally {
      updateUser(null);
      navigate('/login', { replace: true });
    }
  }, [navigate, updateUser]);

  const value = useMemo(() => ({ user, initializing, login, logout }), [user, initializing, login, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth harus dipakai di dalam <AuthProvider>');
  return context;
}
