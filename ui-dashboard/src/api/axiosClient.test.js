import { afterEach, describe, expect, it, vi } from 'vitest';
import axiosClient from './axiosClient';
import toast from 'react-hot-toast';

vi.mock('react-hot-toast', () => ({
  default: { error: vi.fn() },
}));

describe('axiosClient', () => {
  afterEach(() => {
    window.history.replaceState(null, '', '/');
    vi.clearAllMocks();
  });

  it('sends credential cookies with API requests', () => {
    expect(axiosClient.defaults.withCredentials).toBe(true);
  });

  it('does not store or attach bearer tokens in browser storage', async () => {
    window.localStorage.setItem('jwt_token', 'must-not-be-used');
    let requestConfig;

    try {
      await axiosClient.get('/api/auth/me', {
        adapter: async (config) => {
          requestConfig = config;
          return {
            data: {},
            status: 200,
            statusText: 'OK',
            headers: {},
            config,
          };
        },
      });
    } finally {
      window.localStorage.removeItem('jwt_token');
    }

    expect(requestConfig.headers.Authorization).toBeUndefined();
  });

  it('shows the backend error in a toast for non-401 responses', async () => {
    const requestError = {
      response: { status: 400, data: { error: 'Registration failed' } },
    };

    await expect(axiosClient.get('/api/auth/me', {
      adapter: () => Promise.reject(requestError),
    })).rejects.toBe(requestError);

    expect(toast.error).toHaveBeenCalledWith('Registration failed', {
      style: { background: '#1e293b', color: '#fff' },
    });
  });

  it('does not redirect or toast for 401 errors while already on login', async () => {
    window.history.replaceState(null, '', '/login');
    const unauthorized = { response: { status: 401, data: {} } };

    await expect(axiosClient.get('/api/auth/me', {
      adapter: () => Promise.reject(unauthorized),
    })).rejects.toBe(unauthorized);

    expect(window.location.pathname).toBe('/login');
    expect(toast.error).not.toHaveBeenCalled();
  });
});
