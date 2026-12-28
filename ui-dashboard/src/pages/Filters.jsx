import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';

export default function Filters() {
  const [filters, setFilters] = useState([]);
  const [loading, setLoading] = useState(false);

  const load = async () => {
    setLoading(true);
    try {
      const res = await axiosClient.get('/api/market/filters');
      setFilters(res.data || []);
    } catch (e) {
      console.error('Load filters failed', e);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const toggle = async (filter) => {
    try {
      await axiosClient.put(`/api/market/filters/${filter.filterName}`, {
        enabled: !filter.enabled,
        paramsJson: filter.paramsJson || '{}',
      });
      load();
    } catch (e) {
      console.error('Toggle failed', e);
    }
  };

  const updateParams = async (filter, paramsJson) => {
    try {
      await axiosClient.put(`/api/market/filters/${filter.filterName}`, {
        enabled: filter.enabled,
        paramsJson,
      });
      load();
    } catch (e) {
      console.error('Update params failed', e);
    }
  };

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold text-white">Filters</h1>

      <div className="bg-brand-panel rounded border border-slate-700 overflow-hidden">
        <table className="w-full text-sm text-slate-300">
          <thead className="bg-slate-800 text-xs uppercase text-slate-400">
            <tr>
              <th className="px-4 py-3 text-left">Filter</th>
              <th className="px-4 py-3 text-left">Enabled</th>
              <th className="px-4 py-3 text-left">Params JSON</th>
              <th className="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-700">
            {loading ? (
              <tr><td colSpan={4} className="px-4 py-6 text-center">Loading...</td></tr>
            ) : filters.length === 0 ? (
              <tr><td colSpan={4} className="px-4 py-6 text-center">No filters</td></tr>
            ) : filters.map((f) => (
              <tr key={f.id}>
                <td className="px-4 py-3 text-white font-medium">{f.filterName}</td>
                <td className="px-4 py-3">
                  <button
                    onClick={() => toggle(f)}
                    className={`px-3 py-1 rounded text-xs font-bold ${f.enabled ? 'bg-emerald-500/20 text-emerald-400' : 'bg-slate-600/40 text-slate-300'}`}
                  >
                    {f.enabled ? 'ON' : 'OFF'}
                  </button>
                </td>
                <td className="px-4 py-3">
                  <input
                    defaultValue={f.paramsJson || '{}'}
                    onBlur={(e) => updateParams(f, e.target.value)}
                    className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-1 text-white text-xs"
                  />
                </td>
                <td className="px-4 py-3 text-xs text-slate-500">Blur to save params</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}