import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
import DataTable from '../components/DataTable';
import { useNavigate } from 'react-router-dom';

export default function Operations() {
  const navigate = useNavigate();

  const [activeTrades, setActiveTrades] = useState([]);
  const [loadingTrades, setLoadingTrades] = useState(false);

  const [signals, setSignals] = useState([]);
  const [loadingSignals, setLoadingSignals] = useState(false);

  const [audit, setAudit] = useState([]);
  const [loadingAudit, setLoadingAudit] = useState(false);

  const loadAll = async () => {
    setLoadingTrades(true);
    setLoadingSignals(true);
    setLoadingAudit(true);

    try {
      const [tradesRes, signalsRes, auditRes] = await Promise.allSettled([
        axiosClient.get('/api/trading/active'),
        axiosClient.get('/api/market/signals', { params: { page: 0, size: 20, sort: 'id,desc' } }),
        axiosClient.get('/api/trading/audit/recent'),
      ]);

      if (tradesRes.status === 'fulfilled') setActiveTrades(tradesRes.value.data || []);
      if (signalsRes.status === 'fulfilled') setSignals(signalsRes.value.data?.content || []);
      if (auditRes.status === 'fulfilled') setAudit(auditRes.value.data || []);
    } finally {
      setLoadingTrades(false);
      setLoadingSignals(false);
      setLoadingAudit(false);
    }
  };

  useEffect(() => {
    loadAll();
    const timer = setInterval(loadAll, 10000);
    return () => clearInterval(timer);
  }, []);

  const manualExit = async (symbol) => {
    const ok = window.confirm(`Request manual exit for ${symbol}?`);
    if (!ok) return;
    try {
      await axiosClient.post(`/api/trading/exit/${symbol}`);
      loadAll();
    } catch (e) {
      console.error('Manual exit failed', e);
      alert('Manual exit failed');
    }
  };

  const tradeColumns = [
    { key: 'symbol', label: 'Symbol', sortable: true, render: (r) => <span className="text-white font-medium">{r.symbol}</span> },
    { key: 'direction', label: 'Direction', sortable: true },
    { key: 'entryPrice', label: 'Entry', sortable: true, alignRight: true },
    { key: 'trailingStopLoss', label: 'Trail SL', sortable: true, alignRight: true },
    { key: 'targetPrice', label: 'Target', sortable: true, alignRight: true },
    { key: 'liveQuantity', label: 'Qty', sortable: true, alignRight: true },
    {
      key: 'action',
      label: '',
      render: (r) => (
        <button
          onClick={() => manualExit(r.symbol)}
          className="px-2 py-1 text-xs bg-red-500/20 text-red-400 rounded hover:bg-red-500/30"
        >
          Exit
        </button>
      ),
    },
  ];

  const signalColumns = [
    { key: 'tradingSymbol', label: 'Symbol', sortable: true, render: (r) => <span className="text-white">{r.tradingSymbol}</span> },
    { key: 'side', label: 'Side', sortable: true },
    { key: 'accepted', label: 'Accepted', render: (r) => (r.accepted ? 'YES' : 'NO') },
    { key: 'reason', label: 'Reason', sortable: true },
  ];

  const auditColumns = [
    { key: 'createdAt', label: 'Time', sortable: true },
    { key: 'tradingSymbol', label: 'Symbol', sortable: true },
    { key: 'eventType', label: 'Event', sortable: true },
    { key: 'status', label: 'Status', sortable: true },
    { key: 'details', label: 'Details' },
  ];

  return (
    <div className="space-y-8">
      <h1 className="text-2xl font-bold text-white">Operations</h1>

      <section className="space-y-4">
        <div className="flex justify-between items-center">
          <h2 className="text-lg font-semibold text-white">Active Trades</h2>
          <button onClick={() => navigate('/active-trades')} className="text-sm text-brand-accent hover:underline">
            View all
          </button>
        </div>
        <DataTable columns={tradeColumns} rows={activeTrades} loading={loadingTrades} serverSide={false} />
      </section>

      <section className="space-y-4">
        <div className="flex justify-between items-center">
          <h2 className="text-lg font-semibold text-white">Recent Signals</h2>
          <button onClick={() => navigate('/signals')} className="text-sm text-brand-accent hover:underline">
            View all
          </button>
        </div>
        <DataTable columns={signalColumns} rows={signals} loading={loadingSignals} serverSide={false} />
      </section>

      <section className="space-y-4">
        <h2 className="text-lg font-semibold text-white">Recent Audit</h2>
        <DataTable columns={auditColumns} rows={audit} loading={loadingAudit} serverSide={false} />
      </section>
    </div>
  );
}