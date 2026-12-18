import { createContext, useContext, useEffect, useState } from 'react';
import { api, loadSession, saveSession } from './api.js';

const Ctx = createContext(null);
export const useAuth = () => useContext(Ctx);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession());

  useEffect(() => {
    const onLogout = () => setSession(null);
    window.addEventListener('srms-logout', onLogout);
    return () => window.removeEventListener('srms-logout', onLogout);
  }, []);

  const start = (res) => {
    saveSession(res);
    setSession(res);
    return res.user;
  };

  const value = {
    user: session?.user || null,
    login: async (email, password) => start(await api.login({ email, password })),
    register: async (form) => start(await api.register(form)),
    logout: () => {
      saveSession(null);
      setSession(null);
    },
  };
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
