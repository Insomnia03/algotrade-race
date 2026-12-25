import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import Register from './Register';

vi.mock('react-datepicker', () => ({
  default: ({ showMonthDropdown, showYearDropdown }) => (
    <div
      data-testid="date-picker"
      data-month-dropdown={String(showMonthDropdown)}
      data-year-dropdown={String(showYearDropdown)}
    />
  ),
}));

describe('Register form', () => {
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('enables month and year selection for date of birth', () => {
    render(
      <MemoryRouter>
        <Register />
      </MemoryRouter>,
    );

    const datePicker = screen.getByTestId('date-picker');
    expect(datePicker.getAttribute('data-month-dropdown')).toBe('true');
    expect(datePicker.getAttribute('data-year-dropdown')).toBe('true');
  });
});
