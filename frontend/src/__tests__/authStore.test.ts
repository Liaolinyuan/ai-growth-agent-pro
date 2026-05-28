import { describe, it, expect, beforeEach } from 'vitest';
import { useAuthStore } from '../store/authStore';

describe('authStore', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.setState({ token: null, user: null });
  });

  it('setAuth stores token and user', () => {
    const { setAuth } = useAuthStore.getState();
    setAuth('test-token', { id: 1, username: 'user', displayName: 'User', role: 'USER' });

    const state = useAuthStore.getState();
    expect(state.token).toBe('test-token');
    expect(state.user?.username).toBe('user');
    expect(localStorage.getItem('token')).toBe('test-token');
  });

  it('logout clears token and user', () => {
    const { setAuth, logout } = useAuthStore.getState();
    setAuth('token', { id: 1, username: 'u', displayName: 'U', role: 'USER' });
    logout();

    const state = useAuthStore.getState();
    expect(state.token).toBeNull();
    expect(state.user).toBeNull();
    expect(localStorage.getItem('token')).toBeNull();
  });

  it('loadFromStorage restores state', () => {
    localStorage.setItem('token', 'saved-token');
    localStorage.setItem('user', JSON.stringify({ id: 2, username: 'saved', displayName: 'Saved', role: 'ADMIN' }));

    useAuthStore.getState().loadFromStorage();

    const state = useAuthStore.getState();
    expect(state.token).toBe('saved-token');
    expect(state.user?.role).toBe('ADMIN');
  });

  it('loadFromStorage handles invalid JSON', () => {
    localStorage.setItem('token', 'token');
    localStorage.setItem('user', 'invalid-json');

    useAuthStore.getState().loadFromStorage();

    const state = useAuthStore.getState();
    expect(state.token).toBeNull();
  });
});
