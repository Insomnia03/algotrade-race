import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from './App';
import { useAuth } from './context/AuthContext';

vi.mock('./context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('App routes', () => {
  afterEach(() => {
    cleanup();
    window.history.replaceState(null, '', '/');
    vi.clearAllMocks();
  });

  it('renders a lazy-loaded profile route', async () => {
    useAuth.mockReturnValue({
      user: {
        firstname: 'Asha',
        lastname: 'Trader',
        email: 'asha@example.com',
        role: 'USER',
      },
    });
    window.history.replaceState(null, '', '/profile');

    render(<App />);

    expect(await screen.findByRole('heading', { name: 'Asha Trader' })).toBeTruthy();
  });
});
