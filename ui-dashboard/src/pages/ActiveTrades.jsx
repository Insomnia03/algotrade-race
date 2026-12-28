import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
import DataTable from '../components/DataTable';

export default function ActiveTrades() {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(false);

  const load = async () => {
    setLoading(true);
    try {
      const res = await axiosClient.get('/api/trading/active');
      setRows(res.data || []);
    } catch (e) {
      console.error('Failed to load active trades', e);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const columns = [
    { key: 'symbol', label: 'Symbol', sortable: true, render: (r) => <span className="text-white">{r.symbol}</span> },
    { key: 'direction', label: 'Direction', sortable: true },
    { key: 'entryPrice', label: 'Entry', sortable: true, alignRight: true },
    { key: 'trailingStopLoss', label: 'Trail SL', sortable: true, alignRight: true },
    { key: 'targetPrice', label: 'Target', sortable: true, alignRight: true },
    { key: 'liveQuantity', label: 'Live Qty', sortable: true, alignRight: true },
  ];

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold text-white">Active Trades</h1>
      <DataTable
        columns={columns}
        rows={rows}
        loading={loading}
        serverSide={false}
      />
    </div>
  );
}