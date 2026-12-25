import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import axiosClient from '../api/axiosClient';
import { AuthProvider, useAuth } from './AuthContext';

vi.mock('../api/axiosClient', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
  },
}));

function AuthStateProbe() {
  const { user, login, logout, loading, error } = useAuth();
  return (
    <div>
      <span data-testid="loading">{loading ? 'loading' : 'ready'}</span>
      <span data-testid="user">{user?.email ?? 'anonymous'}</span>
      {error && <span role="alert">{error}</span>}
      <button onClick={() => login('trader@example.com', 'correct-password')}>Login</button>
      <button onClick={logout}>Logout</button>
    </div>
  );
}

function renderAuthProvider() {
  return render(
    <AuthProvider>
      <AuthStateProbe />
    </AuthProvider>,
  );
}

describe('AuthProvider', () => {
  afterEach(() => {
    cleanup();
    window.history.replaceState(null, '', '/');
    vi.restoreAllMocks();
  });

  it('restores a user from the server on initial load', async () => {
    axiosClient.get.mockResolvedValueOnce({
      data: { email: 'trader@example.com' },
    });

    renderAuthProvider();

    expect((await screen.findByTestId('user')).textContent).toBe('trader@example.com');
    expect(screen.getByTestId('loading').textContent).toBe('ready');
    expect(axiosClient.get).toHaveBeenCalledWith('/api/auth/me');
  });

  it('finishes initial load as anonymous when the session is unavailable', async () => {
    axiosClient.get.mockRejectedValueOnce(new Error('Unauthorized'));

    renderAuthProvider();

    await waitFor(() => expect(screen.getByTestId('loading').textContent).toBe('ready'));
    expect(screen.getByTestId('user').textContent).toBe('anonymous');
  });

  it('logs in, then loads and stores the profile', async () => {
    const user = { email: 'trader@example.com' };
    axiosClient.get
      .mockRejectedValueOnce(new Error('No existing session'))
      .mockResolvedValueOnce({ data: user });
    axiosClient.post.mockResolvedValueOnce({ data: { message: 'Login successful' } });

    renderAuthProvider();
    await waitFor(() => expect(screen.getByTestId('loading').textContent).toBe('ready'));
    fireEvent.click(screen.getByRole('button', { name: 'Login' }));

    await waitFor(() => {
      expect(screen.getByTestId('user').textContent).toBe(user.email);
    });
    expect(axiosClient.post).toHaveBeenCalledWith('/api/auth/authenticate', {
      email: 'trader@example.com',
      password: 'correct-password',
    });
    expect(axiosClient.get).toHaveBeenLastCalledWith('/api/auth/me');
  });

  it('shows the server login error and leaves the user signed out', async () => {
    axiosClient.get.mockRejectedValueOnce(new Error('No existing session'));
    axiosClient.post.mockRejectedValueOnce({
      response: { data: { error: 'Invalid email or password' } },
    });

    renderAuthProvider();
    await waitFor(() => expect(screen.getByTestId('loading').textContent).toBe('ready'));
    fireEvent.click(screen.getByRole('button', { name: 'Login' }));

    expect((await screen.findByRole('alert')).textContent).toBe('Invalid email or password');
    expect(screen.getByTestId('user').textContent).toBe('anonymous');
  });

  it('clears local user state after logout even if the request fails', async () => {
    window.history.replaceState(null, '', '/login');
    axiosClient.get.mockResolvedValueOnce({ data: { email: 'trader@example.com' } });
    axiosClient.post.mockRejectedValueOnce(new Error('Network error'));
    const errorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});

    renderAuthProvider();
    await waitFor(() => expect(screen.getByTestId('user').textContent).toBe('trader@example.com'));
    fireEvent.click(screen.getByRole('button', { name: 'Logout' }));

    await waitFor(() => expect(screen.getByTestId('user').textContent).toBe('anonymous'));
    expect(axiosClient.post).toHaveBeenCalledWith('/api/auth/logout');
    expect(errorSpy).toHaveBeenCalledWith('Logout failed', expect.any(Error));
  });
});
