import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from './App';
import { useAuth } from './context/AuthContext';

const profileModule = vi.hoisted(() => {
  let resolveModule;
  const modulePromise = new Promise((resolve) => {
    resolveModule = resolve;
  });

  return {
    modulePromise,
    resolveProfile: (component) => resolveModule({ default: component }),
  };
});

vi.mock('./context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('./pages/Profile', () => profileModule.modulePromise);

function LoadedProfile() {
  return <p>Lazy profile loaded</p>;
}

describe('App lazy routes', () => {
  afterEach(() => {
    cleanup();
    window.history.replaceState(null, '', '/');
    vi.clearAllMocks();
  });

  it('shows the Suspense fallback until a lazy route resolves', async () => {
    useAuth.mockReturnValue({
      user: { firstname: 'Asha', lastname: 'Trader', role: 'USER' },
    });
    window.history.replaceState(null, '', '/profile');

    render(<App />);

    expect(screen.getByText('Loading...')).toBeTruthy();
    profileModule.resolveProfile(LoadedProfile);
    expect(await screen.findByText('Lazy profile loaded')).toBeTruthy();
  });
});
