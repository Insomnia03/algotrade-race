import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
import { useNavigate } from 'react-router-dom';

function formatIST(date) {
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(date);
}

function isMarketOpenIST(date) {
  const parts = new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).formatToParts(date);

  const hour = Number(parts.find(p => p.type === 'hour')?.value || 0);
  const minute = Number(parts.find(p => p.type === 'minute')?.value || 0);
  const total = hour * 60 + minute;
  const start = 9 * 60 + 15;
  const end = 15 * 60;
  return total >= start && total <= end;
}

export default function TopBar() {
  const navigate = useNavigate();
  const [mode, setMode] = useState('—');
  const [scheduler, setScheduler] = useState(null);
  const [kotakActive, setKotakActive] = useState(false);
  const [zerodhaActive, setZerodhaActive] = useState(false);
  const [now, setNow] = useState(new Date());

  const loadStatus = async () => {
    try {
      const [modeRes, schedRes, kotakRes] = await Promise.allSettled([
        axiosClient.get('/api/market/settings/mode'),
        axiosClient.get('/api/market/scheduler/status'),
        axiosClient.get('/api/market/kotak-token'),
      ]);

      if (modeRes.status === 'fulfilled') setMode(modeRes.value.data);
      if (schedRes.status === 'fulfilled') setScheduler(schedRes.value.data);
      if (kotakRes.status === 'fulfilled') setKotakActive(!!kotakRes.value.data.active);

      // Zerodha status: no direct endpoint yet; we can add later.
      // For now, infer from login-url / callback success is not reliable.
      // We will add a zerodha-token endpoint later.
    } catch (e) {
      console.error('TopBar status load failed', e);
    }
  };

  useEffect(() => {
    loadStatus();
    const timer = setInterval(() => setNow(new Date()), 1000);
    const statusTimer = setInterval(loadStatus, 15000);
    return () => {
      clearInterval(timer);
      clearInterval(statusTimer);
    };
  }, []);

  const marketOpen = isMarketOpenIST(now);

  return (
    <div className="h-14 bg-brand-panel border-b border-slate-700 flex items-center justify-between px-6 text-sm">
      <div className="flex items-center gap-6">
        <span className="font-semibold text-white">AlgoTrade Console</span>

        <span className={`px-2 py-1 rounded text-xs font-bold ${mode === 'LIVE' ? 'bg-red-500/20 text-red-400' : 'bg-emerald-500/20 text-emerald-400'}`}>
          {mode}
        </span>

        <span className={`px-2 py-1 rounded text-xs font-bold ${scheduler?.enabled ? 'bg-emerald-500/20 text-emerald-400' : 'bg-amber-500/20 text-amber-400'}`}>
          Scheduler {scheduler?.enabled ? 'ON' : 'OFF'}
        </span>

        <span className={`px-2 py-1 rounded text-xs font-bold ${marketOpen ? 'bg-emerald-500/20 text-emerald-400' : 'bg-slate-500/20 text-slate-300'}`}>
          Market {marketOpen ? 'OPEN' : 'CLOSED'}
        </span>

        <span className="text-slate-400">IST {formatIST(now)}</span>
      </div>

      <div className="flex items-center gap-4">
        <button
          onClick={() => navigate('/data/brokers')}
          className={`px-2 py-1 rounded text-xs font-bold ${kotakActive ? 'bg-emerald-500/20 text-emerald-400' : 'bg-amber-500/20 text-amber-400'}`}
          title="Kotak token status"
        >
          Kotak {kotakActive ? 'OK' : 'MISSING'}
        </button>

        <button
          onClick={() => navigate('/data/brokers')}
          className={`px-2 py-1 rounded text-xs font-bold ${zerodhaActive ? 'bg-emerald-500/20 text-emerald-400' : 'bg-amber-500/20 text-amber-400'}`}
          title="Zerodha token status"
        >
          Zerodha {zerodhaActive ? 'OK' : 'LOGIN'}
        </button>
      </div>
    </div>
  );
}