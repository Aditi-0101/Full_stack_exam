import { create } from 'zustand';
import { api } from '../api/client';
import type { UserSummary } from '../types/api';

interface AuthState {
  token: string | null;
  user: UserSummary | null;
  loading: boolean;
  initialized: boolean;
  login: (usernameOrEmail: string, password: string) => Promise<void>;
  register: (username: string, email: string, password: string, displayName: string) => Promise<void>;
  logout: () => void;
  hydrate: () => Promise<void>;
}

const TOKEN_KEY = 'syncroom_token';
const USER_KEY = 'syncroom_user';

export const useAuthStore = create<AuthState>((set) => ({
  token: localStorage.getItem(TOKEN_KEY),
  user: (() => {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as UserSummary;
    } catch {
      return null;
    }
  })(),
  loading: false,
  initialized: false,

  login: async (usernameOrEmail, password) => {
    set({ loading: true });
    try {
      const res = await api.auth.login({ usernameOrEmail, password });
      localStorage.setItem(TOKEN_KEY, res.token);
      localStorage.setItem(USER_KEY, JSON.stringify(res.user));
      set({ token: res.token, user: res.user, loading: false, initialized: true });
    } catch (err) {
      set({ loading: false });
      throw err;
    }
  },

  register: async (username, email, password, displayName) => {
    set({ loading: true });
    try {
      const res = await api.auth.register({ username, email, password, displayName });
      localStorage.setItem(TOKEN_KEY, res.token);
      localStorage.setItem(USER_KEY, JSON.stringify(res.user));
      set({ token: res.token, user: res.user, loading: false, initialized: true });
    } catch (err) {
      set({ loading: false });
      throw err;
    }
  },

  logout: () => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    set({ token: null, user: null, initialized: true });
  },

  hydrate: async () => {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) {
      set({ initialized: true, token: null, user: null });
      return;
    }
    try {
      const me = await api.auth.me();
      localStorage.setItem(USER_KEY, JSON.stringify(me));
      set({ user: me, initialized: true });
    } catch {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
      set({ token: null, user: null, initialized: true });
    }
  },
}));
