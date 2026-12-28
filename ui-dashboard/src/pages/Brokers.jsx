import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';

export default function Brokers() {
  const [zerodhaUrl, setZerodhaUrl] = useState('');
  const [requestToken, setRequestToken] = useState('');
  const [kotakStatus, setKotakStatus] = useState(null);
  const [kotakForm, setKotakForm] = useState({
    sid: '',
    auth: '',
    authorization: '',
    neofinKey: 'neotradeapi',
  });
  const [msg, setMsg] = useState('');
  const [loading, setLoading] = useState(false);

  const loadStatus = async () => {
    try {
      const res = await axiosClient.get('/api/market/kotak-token');
      setKotakStatus(res.data);
    } catch (e) {
      console.error('Kotak status load failed', e);
    }
  };

  useEffect(() => {
    loadStatus();
  }, []);

  const getLoginUrl = async () => {
    try {
      const res = await axiosClient.get('/api/market/login-url');
      setZerodhaUrl(res.data.loginUrl);
      setMsg('Open the Zerodha login URL, then paste the request_token');
    } catch (e) {
      console.error('Login URL failed', e);
      setMsg('Failed to get Zerodha login URL');
    }
  };

  const submitCallback = async () => {
    if (!requestToken.trim()) return;
    setLoading(true);
    try {
      await axiosClient.post('/api/market/callback', null, { params: { requestToken: requestToken.trim() } });
      setMsg('Zerodha token saved');
      setRequestToken('');
    } catch (e) {
      console.error('Callback failed', e);
      setMsg('Failed to save Zerodha token');
    } finally {
      setLoading(false);
    }
  };

  const saveKotak = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      await axiosClient.post('/api/market/kotak-token', kotakForm);
      setMsg('Kotak token saved');
      setKotakForm({ sid: '', auth: '', authorization: '', neofinKey: 'neotradeapi' });
      loadStatus();
    } catch (e) {
      console.error('Kotak save failed', e);
      setMsg('Failed to save Kotak token');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-8">
      <h1 className="text-2xl font-bold text-white">Broker Connections</h1>

      {msg && <div className="bg-slate-800 border border-slate-700 text-slate-200 px-4 py-2 rounded text-sm">{msg}</div>}

      {/* Zerodha */}
      <section className="bg-brand-panel border border-slate-700 rounded-xl p-6 space-y-4">
        <h2 className="text-lg font-semibold text-white">Zerodha Kite</h2>

        <div className="flex gap-3">
          <button onClick={getLoginUrl} className="px-4 py-2 bg-brand-accent text-white rounded-lg text-sm">
            Get Login URL
          </button>
          {zerodhaUrl && (
            <a href={zerodhaUrl} target="_blank" rel="noreferrer" className="px-4 py-2 bg-slate-700 text-white rounded-lg text-sm">
              Open Login URL
            </a>
          )}
        </div>

        <div className="flex gap-3">
          <input
            value={requestToken}
            onChange={(e) => setRequestToken(e.target.value)}
            placeholder="Paste request_token from callback URL"
            className="flex-1 bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white text-sm"
          />
          <button onClick={submitCallback} disabled={loading} className="px-4 py-2 bg-emerald-600 text-white rounded-lg text-sm">
            Save Token
          </button>
        </div>
      </section>

      {/* Kotak */}
      <section className="bg-brand-panel border border-slate-700 rounded-xl p-6 space-y-4">
        <h2 className="text-lg font-semibold text-white">Kotak Neo</h2>

        <div className="text-sm text-slate-300">
          Status: {kotakStatus?.active ? (
            <span className="text-emerald-400 font-semibold">Active</span>
          ) : (
            <span className="text-amber-400 font-semibold">Missing</span>
          )}
        </div>

        {kotakStatus?.active && (
          <div className="text-xs text-slate-400 space-y-1">
            <div>SID: {kotakStatus.sidMasked}</div>
            <div>Auth: {kotakStatus.authMasked}</div>
            <div>Authorization: {kotakStatus.authorizationMasked}</div>
            <div>NeoFinKey: {kotakStatus.neofinKey}</div>
            <div>Updated: {kotakStatus.updatedAt}</div>
          </div>
        )}

        <form onSubmit={saveKotak} className="space-y-3 text-sm">
          <input
            value={kotakForm.sid}
            onChange={(e) => setKotakForm({ ...kotakForm, sid: e.target.value })}
            placeholder="Sid"
            className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white"
            required
          />
          <textarea
            value={kotakForm.auth}
            onChange={(e) => setKotakForm({ ...kotakForm, auth: e.target.value })}
            placeholder="Auth"
            rows={2}
            className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white"
            required
          />
          <textarea
            value={kotakForm.authorization}
            onChange={(e) => setKotakForm({ ...kotakForm, authorization: e.target.value })}
            placeholder="Authorization (Bearer ...)"
            rows={2}
            className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white"
            required
          />
          <input
            value={kotakForm.neofinKey}
            onChange={(e) => setKotakForm({ ...kotakForm, neofinKey: e.target.value })}
            placeholder="neo-fin-key"
            className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white"
          />
          <button type="submit" disabled={loading} className="px-4 py-2 bg-brand-accent text-white rounded-lg text-sm">
            Save Kotak Token
          </button>
        </form>
      </section>
    </div>
  );
}