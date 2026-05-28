import { create } from 'zustand';

interface User {
  id: number;
  username: string;
  displayName: string;
  role: string;
  createdAt?: string;
}

interface AuthState {
  token: string | null;
  user: User | null;
  setAuth: (token: string, user: User) => void;
  logout: () => void;
  loadFromStorage: () => void;
  refreshUser: () => Promise<void>;
}

export const useAuthStore = create<AuthState>((set) => ({
  token: null,
  user: null,

  setAuth: (token, user) => {
    localStorage.setItem('token', token);
    localStorage.setItem('user', JSON.stringify(user));
    set({ token, user });
  },

  logout: () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    set({ token: null, user: null });
  },

  loadFromStorage: () => {
    const token = localStorage.getItem('token');
    const userStr = localStorage.getItem('user');
    if (token && userStr) {
      try {
        set({ token, user: JSON.parse(userStr) });
      } catch {
        localStorage.removeItem('token');
        localStorage.removeItem('user');
      }
    }
  },

  refreshUser: async () => {
    const token = localStorage.getItem('token');
    if (!token) return;
    try {
      const { authApi } = await import('../api/client');
      const res = await authApi.me();
      const user = res.data.data;
      if (user) {
        localStorage.setItem('user', JSON.stringify(user));
        set({ user });
      }
    } catch {
      // token invalid, logout silently (don't redirect here, let interceptor handle)
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      set({ token: null, user: null });
    }
  },
}));
