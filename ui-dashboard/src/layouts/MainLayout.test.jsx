import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import MainLayout from './MainLayout';
import { useAuth } from '../context/AuthContext';

vi.mock('../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('MainLayout role-specific navigation', () => {
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it.each(['ADMIN', 'PREMIUM_USER'])('shows Algo Trading for %s users', (role) => {
    useAuth.mockReturnValue({
      user: { firstname: 'Asha', lastname: 'Trader', role },
      logout: vi.fn(),
    });

    render(
      <MemoryRouter>
        <MainLayout />
      </MemoryRouter>,
    );

    expect(screen.getByText('Algo Trading')).toBeTruthy();
  });

  it('hides Algo Trading from regular users', () => {
    useAuth.mockReturnValue({
      user: { firstname: 'Asha', lastname: 'Trader', role: 'USER' },
      logout: vi.fn(),
    });

    render(
      <MemoryRouter>
        <MainLayout />
      </MemoryRouter>,
    );

    expect(screen.queryByText('Algo Trading')).toBeNull();
  });
});
