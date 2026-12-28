import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
// import DataTable from '../components/DataTable';
// import DataTable from '../components/DataTable';
import DataTable from '../components/DataTable';

export default function Signals() {
  const [data, setData] = useState({
    content: [],
    totalElements: 0,
    totalPages: 0,
    number: 0,
    size: 20,
  });
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [sort, setSort] = useState('id,desc');
  const [filter, setFilter] = useState('');
  const [loading, setLoading] = useState(false);

  const fetchSignals = async () => {
    setLoading(true);
    try {
      const params = { page, size, sort };
      if (filter.trim()) params.filter = filter.trim();

      const res = await axiosClient.get('/api/market/signals', { params });
      setData(res.data);
    } catch (e) {
      console.error('Failed to load signals', e);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchSignals();
  }, [page, size, sort, filter]);

  const columns = [
    { key: 'id', label: 'ID', sortable: true },
    { key: 'tradingSymbol', label: 'Symbol', sortable: true, render: (r) => <span className="text-white">{r.tradingSymbol}</span> },
    { key: 'side', label: 'Side', sortable: true },
    { key: 'accepted', label: 'Accepted', render: (r) => (r.accepted ? 'YES' : 'NO') },
    { key: 'reason', label: 'Reason', sortable: true },
    { key: 'createdAt', label: 'Created', sortable: true },
  ];

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold text-white">Signal Decisions</h1>
      <DataTable
        columns={columns}
        rows={data.content}
        loading={loading}
        serverSide={true}
        total={data.totalElements}
        page={page}
        size={size}
        sort={sort}
        filter={filter}
        onPageChange={setPage}
        onSizeChange={(s) => { setSize(s); setPage(0); }}
        onSortChange={setSort}
        onFilterChange={(f) => { setFilter(f); setPage(0); }}
      />
    </div>
  );
}