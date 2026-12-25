import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import ProtectedRoute from './ProtectedRoute';
import { useAuth } from '../context/AuthContext';

vi.mock('../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

function renderProtectedRoute() {
  return render(
    <MemoryRouter initialEntries={['/dashboard']}>
      <Routes>
        <Route element={<ProtectedRoute />}>
          <Route path="/dashboard" element={<p>Private dashboard</p>} />
        </Route>
        <Route path="/login" element={<p>Login page</p>} />
      </Routes>
    </MemoryRouter>,
  );
}

describe('ProtectedRoute', () => {
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('shows the skeleton while the session is loading', () => {
    useAuth.mockReturnValue({ user: null, loading: true });

    const { container } = renderProtectedRoute();

    expect(container.querySelector('.animate-pulse')).toBeTruthy();
    expect(screen.queryByText('Private dashboard')).toBeNull();
  });

  it('redirects anonymous users to login after session loading', () => {
    useAuth.mockReturnValue({ user: null, loading: false });

    renderProtectedRoute();

    expect(screen.getByText('Login page')).toBeTruthy();
  });

  it('renders protected content for an authenticated user', () => {
    useAuth.mockReturnValue({ user: { email: 'trader@example.com' }, loading: false });

    renderProtectedRoute();

    expect(screen.getByText('Private dashboard')).toBeTruthy();
  });
});
