import { useState } from 'react';
import axiosClient from '../api/axiosClient';

export default function Universe() {
  const [loadingKey, setLoadingKey] = useState('');
  const [result, setResult] = useState({});
  const [error, setError] = useState('');

  const call = async (key, url) => {
    setLoadingKey(key);
    setError('');
    try {
      const res = await axiosClient.post(url);
      setResult((prev) => ({ ...prev, [key]: res.data }));
    } catch (e) {
      console.error(url, e);
      setError(`${key} failed: ${e.response?.data?.error || e.message}`);
    } finally {
      setLoadingKey('');
    }
  };

  return (
    <div className="space-y-8">
      <h1 className="text-2xl font-bold text-white">Universe & Precompute</h1>

      {error && (
        <div className="bg-red-500/10 border border-red-500 text-red-400 px-4 py-2 rounded text-sm">
          {error}
        </div>
      )}

      <section className="bg-brand-panel border border-slate-700 rounded-xl p-6 space-y-4">
        <h2 className="text-lg font-semibold text-white">Instruments</h2>
        <p className="text-sm text-slate-400">
          Sync NSE EQ instruments filtered by CSV universe.
        </p>
        <button
          onClick={() => call('instruments', '/api/market/instruments/sync')}
          disabled={!!loadingKey}
          className="px-4 py-2 bg-brand-accent text-white rounded-lg text-sm"
        >
          {loadingKey === 'instruments' ? 'Syncing...' : 'Sync Instruments'}
        </button>
        {result.instruments && (
          <div className="text-sm text-emerald-400">Count: {result.instruments.count}</div>
        )}
      </section>

      <section className="bg-brand-panel border border-slate-700 rounded-xl p-6 space-y-4">
        <h2 className="text-lg font-semibold text-white">Volume Analysis</h2>
        <p className="text-sm text-slate-400">Refresh 20-day 5-min volume averages.</p>
        <button
          onClick={() => call('volume', '/api/market/volume/refresh')}
          disabled={!!loadingKey}
          className="px-4 py-2 bg-brand-accent text-white rounded-lg text-sm"
        >
          {loadingKey === 'volume' ? 'Refreshing...' : 'Refresh Volume'}
        </button>
        {result.volume && (
          <div className="text-sm text-emerald-400">Count: {result.volume.count}</div>
        )}
      </section>

      <section className="bg-brand-panel border border-slate-700 rounded-xl p-6 space-y-4">
        <h2 className="text-lg font-semibold text-white">Average True Range</h2>
        <p className="text-sm text-slate-400">Refresh 10-day 15-min ATR (21 periods).</p>
        <button
          onClick={() => call('atr', '/api/market/atr/refresh')}
          disabled={!!loadingKey}
          className="px-4 py-2 bg-brand-accent text-white rounded-lg text-sm"
        >
          {loadingKey === 'atr' ? 'Refreshing...' : 'Refresh ATR'}
        </button>
        {result.atr && (
          <div className="text-sm text-emerald-400">Count: {result.atr.count}</div>
        )}
      </section>
    </div>
  );
}