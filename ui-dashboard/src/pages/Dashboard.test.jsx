import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { afterEach, describe, expect, it, vi } from 'vitest';
import tradingReducer from '../store/tradingSlice';
import Dashboard from './Dashboard';

function renderDashboard(position = { id: 'one', symbol: 'NIFTY50', qty: 2, entry: 100, current: 100, pnl: 0 }) {
  const store = configureStore({
    reducer: { trading: tradingReducer },
    preloadedState: {
      trading: { activePositions: [position], totalPnl: position.pnl },
    },
  });

  render(
    <Provider store={store}>
      <Dashboard />
    </Provider>,
  );
  return store;
}

describe('Dashboard', () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('renders market status and active positions from Redux state', () => {
    renderDashboard();

    expect(screen.getByText('OPEN')).toBeTruthy();
    expect(screen.getByText('NIFTY50')).toBeTruthy();
    expect(screen.getByText('Active Positions').parentElement.parentElement
      .querySelector('p').textContent).toBe('1');
  });

  it('adds a simulated position and updates total PnL', () => {
    vi.spyOn(Math, 'random').mockReturnValue(0.5);
    const store = renderDashboard();

    fireEvent.click(screen.getByRole('button', { name: /simulate trade/i }));

    expect(screen.getByText('STOCK_50')).toBeTruthy();
    expect(screen.getByText('₹500.00')).toBeTruthy();
    expect(store.getState().trading.activePositions).toHaveLength(2);
  });

  it('refreshes current prices and recalculates negative PnL', () => {
    vi.spyOn(Math, 'random').mockReturnValue(0);
    renderDashboard();

    fireEvent.click(screen.getByRole('button', { name: /refresh prices/i }));

    const row = screen.getByRole('row', { name: /NIFTY50/ });
    const cells = within(row).getAllByRole('cell');
    expect(cells[3].textContent).toBe('₹90.00');
    expect(cells[4].textContent).toBe('₹-20.00');
    expect(screen.getByText('Total PnL').parentElement.parentElement
      .querySelector('p').textContent).toBe('₹-20.00');
  });
});
