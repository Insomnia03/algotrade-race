import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
import DataTable from '../components/DataTable';

export default function Audit() {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(false);

  const load = async () => {
    setLoading(true);
    try {
      const res = await axiosClient.get('/api/trading/audit/recent');
      setRows(res.data || []);
    } catch (e) {
      console.error('Failed to load audit', e);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const columns = [
    { key: 'id', label: 'ID', sortable: true },
    { key: 'createdAt', label: 'Time', sortable: true },
    { key: 'tradingSymbol', label: 'Symbol', sortable: true, render: (r) => <span className="text-white">{r.tradingSymbol}</span> },
    { key: 'eventType', label: 'Event', sortable: true },
    { key: 'status', label: 'Status', sortable: true },
    { key: 'triggerPrice', label: 'Price', sortable: true, alignRight: true },
    { key: 'details', label: 'Details' },
  ];

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold text-white">Execution Audit</h1>
      <DataTable columns={columns} rows={rows} loading={loading} serverSide={false} />
    </div>
  );
}