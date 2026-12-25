import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import Profile from './Profile';
import { useAuth } from '../context/AuthContext';

vi.mock('../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('Profile', () => {
  afterEach(() => {
    cleanup();
  });

  it('renders profile details and generation tag from the current user', () => {
    useAuth.mockReturnValue({
      user: {
        firstname: 'Asha',
        lastname: 'Trader',
        email: 'asha@example.com',
        phoneNumber: '9876543210',
        dateOfBirth: '1990-06-15',
        annualIncome: 100000,
        role: 'PREMIUM_USER',
      },
    });

    render(
      <MemoryRouter>
        <Profile />
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: 'Asha Trader' })).toBeTruthy();
    expect(screen.getByText('asha@example.com')).toBeTruthy();
    expect(screen.getByText('9876543210')).toBeTruthy();
    expect(screen.getByText('PREMIUM_USER')).toBeTruthy();
    expect(screen.getByText('Millennial — The Digital Pioneer')).toBeTruthy();
    expect(screen.getByText('₹1,00,000')).toBeTruthy();
  });

  it('shows fallbacks when optional profile fields are missing', () => {
    useAuth.mockReturnValue({ user: { firstname: 'Asha', lastname: 'Trader' } });

    render(
      <MemoryRouter>
        <Profile />
      </MemoryRouter>,
    );

    expect(screen.getByText('N/A')).toBeTruthy();
    expect(screen.getByText('USER')).toBeTruthy();
    expect(screen.getByText('₹0')).toBeTruthy();
  });
});
