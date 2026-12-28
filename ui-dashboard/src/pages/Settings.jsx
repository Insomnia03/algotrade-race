import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';

export default function Settings() {
  const [mode, setMode] = useState('DEMO');
  const [msg, setMsg] = useState('');
  const [loading, setLoading] = useState(false);

  const loadMode = async () => {
    try {
      const res = await axiosClient.get('/api/market/settings/mode');
      setMode(res.data);
    } catch (e) {
      console.error('Failed to load mode', e);
    }
  };

  useEffect(() => {
    loadMode();
  }, []);

  const changeMode = async (nextMode) => {
    const confirm = window.confirm(
      nextMode === 'LIVE'
        ? 'Switch to LIVE trading? Real orders will be placed via Kotak.'
        : 'Switch to DEMO mode?'
    );
    if (!confirm) return;

    setLoading(true);
    setMsg('');
    try {
      await axiosClient.put('/api/market/settings/mode', null, { params: { mode: nextMode } });
      setMode(nextMode);
      setMsg(`Mode updated to ${nextMode}`);
    } catch (e) {
      console.error('Failed to update mode', e);
      setMsg('Failed to update mode');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold text-white">Settings</h1>

      <section className="bg-brand-panel border border-slate-700 rounded-xl p-6 space-y-4 max-w-md">
        <h2 className="text-lg font-semibold text-white">Trading Mode</h2>

        <p className="text-sm text-slate-400">
          Current mode: <span className={mode === 'LIVE' ? 'text-red-400 font-bold' : 'text-emerald-400 font-bold'}>{mode}</span>
        </p>

        <div className="flex gap-3">
          <button
            onClick={() => changeMode('DEMO')}
            disabled={loading || mode === 'DEMO'}
            className="px-4 py-2 bg-emerald-600 text-white rounded-lg text-sm disabled:opacity-40"
          >
            Set DEMO
          </button>

          <button
            onClick={() => changeMode('LIVE')}
            disabled={loading || mode === 'LIVE'}
            className="px-4 py-2 bg-red-600 text-white rounded-lg text-sm disabled:opacity-40"
          >
            Set LIVE
          </button>
        </div>

        {msg && <div className="text-sm text-slate-300">{msg}</div>}
      </section>
    </div>
  );
}