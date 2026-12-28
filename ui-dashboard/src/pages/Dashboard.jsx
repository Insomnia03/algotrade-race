import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
import DataTable from '../components/DataTable';

export default function Dashboard() {
  const [positions, setPositions] = useState([]);
  const [summary, setSummary] = useState({ activeCount: 0, totalQuantity: 0, totalPnl: 0 });
  const [loading, setLoading] = useState(false);

  const loadSnapshot = async () => {
    setLoading(true);
    try {
      const res = await axiosClient.get('/api/trading/snapshot');
      setPositions(res.data.positions || []);
      setSummary(res.data.summary || { activeCount: 0, totalQuantity: 0, totalPnl: 0 });
    } catch (e) {
      console.error('Snapshot load failed', e);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadSnapshot();
    const timer = setInterval(loadSnapshot, 10000);
    return () => clearInterval(timer);
  }, []);

  const columns = [
    { key: 'symbol', label: 'Symbol', sortable: true, render: (r) => <span className="text-white">{r.symbol}</span> },
    { key: 'direction', label: 'Direction', sortable: true },
    { key: 'entryPrice', label: 'Entry', sortable: true, alignRight: true },
    { key: 'lastLtp', label: 'LTP', sortable: true, alignRight: true },
    { key: 'liveQuantity', label: 'Qty', sortable: true, alignRight: true },
    { key: 'trailingStopLoss', label: 'Trail SL', sortable: true, alignRight: true },
    { key: 'targetPrice', label: 'Target', sortable: true, alignRight: true },
    { key: 'pnl', label: 'PnL', sortable: true, alignRight: true, render: (r) => (
      <span className={r.pnl >= 0 ? 'text-emerald-400' : 'text-red-400'}>
        {r.pnl.toFixed(2)}
      </span>
    )},
  ];

  return (
    <div className="space-y-8">
      <h1 className="text-2xl font-bold text-white">Dashboard</h1>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="bg-brand-panel p-6 rounded-xl border border-slate-700">
          <div className="text-slate-400 text-sm">Active Trades</div>
          <div className="text-3xl font-bold text-white mt-2">{summary.activeCount}</div>
        </div>

        <div className="bg-brand-panel p-6 rounded-xl border border-slate-700">
          <div className="text-slate-400 text-sm">Total Quantity</div>
          <div className="text-3xl font-bold text-white mt-2">{summary.totalQuantity}</div>
        </div>

        <div className="bg-brand-panel p-6 rounded-xl border border-slate-700">
          <div className="text-slate-400 text-sm">Estimated PnL</div>
          <div className={`text-3xl font-bold mt-2 ${summary.totalPnl >= 0 ? 'text-emerald-400' : 'text-red-400'}`}>
            {summary.totalPnl.toFixed(2)}
          </div>
        </div>
      </div>

      <section className="space-y-4">
        <h2 className="text-lg font-semibold text-white">Active Positions</h2>
        <DataTable columns={columns} rows={positions} loading={loading} serverSide={false} />
      </section>
    </div>
  );
}