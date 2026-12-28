import { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
import DataTable from '../components/DataTable';

const emptyForm = {
  name: '',
  side: 'BOTH',
  riskAmount: 200,
  atrMultiplier: 1.0,
  target1Multiplier: 1.0,
  target2Multiplier: 1.8,
  target3Multiplier: 2.8,
  trailStopLoss: 100,
  isDefault: false,
  isActive: true,
};

export default function RiskProfiles() {
  const [profiles, setProfiles] = useState([]);
  const [loading, setLoading] = useState(false);
  const [showDrawer, setShowDrawer] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(emptyForm);

  const load = async () => {
    setLoading(true);
    try {
      const res = await axiosClient.get('/api/market/risk-profiles');
      setProfiles(res.data || []);
    } catch (e) {
      console.error('Load risk profiles failed', e);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openCreate = () => {
    setEditing(null);
    setForm(emptyForm);
    setShowDrawer(true);
  };

  const openEdit = (profile) => {
    setEditing(profile);
    setForm({
      name: profile.name || '',
      side: profile.side || 'BOTH',
      riskAmount: profile.riskAmount ?? 200,
      atrMultiplier: profile.atrMultiplier ?? 1.0,
      target1Multiplier: profile.target1Multiplier ?? 1.0,
      target2Multiplier: profile.target2Multiplier ?? 1.8,
      target3Multiplier: profile.target3Multiplier ?? 2.8,
      trailStopLoss: profile.trailStopLoss ?? 100,
      isDefault: !!profile.isDefault,
      isActive: profile.isActive !== false,
    });
    setShowDrawer(true);
  };

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target;
    setForm((prev) => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value,
    }));
  };

  const save = async (e) => {
    e.preventDefault();
    try {
      const payload = {
        ...form,
        riskAmount: Number(form.riskAmount),
        atrMultiplier: Number(form.atrMultiplier),
        target1Multiplier: Number(form.target1Multiplier),
        target2Multiplier: Number(form.target2Multiplier),
        target3Multiplier: Number(form.target3Multiplier),
        trailStopLoss: Number(form.trailStopLoss),
      };

      if (editing) {
        await axiosClient.put(`/api/market/risk-profiles/${editing.id}`, payload);
      } else {
        await axiosClient.post('/api/market/risk-profiles', payload);
      }

      setShowDrawer(false);
      load();
    } catch (e) {
      console.error('Save risk profile failed', e);
      alert('Save failed');
    }
  };

  const remove = async (id) => {
    if (!window.confirm('Deactivate this profile?')) return;
    try {
      await axiosClient.delete(`/api/market/risk-profiles/${id}`);
      load();
    } catch (e) {
      console.error('Delete failed', e);
    }
  };

  const columns = [
    {
      key: 'name',
      label: 'Name',
      sortable: true,
      render: (r) => (
        <span className="text-white font-medium">
          {r.name} {r.isDefault && <span className="text-xs text-emerald-400">(default)</span>}
        </span>
      ),
    },
    { key: 'side', label: 'Side', sortable: true },
    { key: 'riskAmount', label: 'Risk Amount', sortable: true, alignRight: true },
    { key: 'atrMultiplier', label: 'ATR Mult', sortable: true, alignRight: true },
    { key: 'target1Multiplier', label: 'T1', alignRight: true },
    { key: 'target2Multiplier', label: 'T2', alignRight: true },
    { key: 'target3Multiplier', label: 'T3', alignRight: true },
    { key: 'trailStopLoss', label: 'Trail SL', alignRight: true },
    {
      key: 'actions',
      label: '',
      render: (r) => (
        <div className="flex gap-2 justify-end">
          <button onClick={() => openEdit(r)} className="text-xs px-2 py-1 bg-slate-700 rounded">Edit</button>
          <button onClick={() => remove(r.id)} className="text-xs px-2 py-1 bg-red-500/20 text-red-400 rounded">Deactivate</button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <div className="flex justify-between items-center">
        <h1 className="text-2xl font-bold text-white">Risk Profiles</h1>
        <button onClick={openCreate} className="px-4 py-2 bg-brand-accent text-white rounded-lg text-sm">
          New Profile
        </button>
      </div>

      <DataTable columns={columns} rows={profiles} loading={loading} serverSide={false} />

      {showDrawer && (
        <div className="fixed inset-0 bg-black/50 flex justify-end z-50">
          <div className="w-full max-w-md bg-brand-panel h-full p-6 overflow-auto">
            <div className="flex justify-between items-center mb-4">
              <h2 className="text-lg font-bold text-white">{editing ? 'Edit Profile' : 'New Profile'}</h2>
              <button onClick={() => setShowDrawer(false)} className="text-slate-400">✕</button>
            </div>

            <form onSubmit={save} className="space-y-3 text-sm">
              <div>
                <label className="block text-slate-400 mb-1">Name</label>
                <input name="name" value={form.name} onChange={handleChange} required className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white" />
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Side</label>
                <select name="side" value={form.side} onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white">
                  <option value="BOTH">BOTH</option>
                  <option value="BUY">BUY</option>
                  <option value="SELL">SELL</option>
                </select>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Risk Amount</label>
                  <input type="number" step="0.01" name="riskAmount" value={form.riskAmount} onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white" />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">ATR Multiplier</label>
                  <input type="number" step="0.01" name="atrMultiplier" value={form.atrMultiplier} onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white" />
                </div>
              </div>

              <div className="grid grid-cols-3 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">T1 Mult</label>
                  <input type="number" step="0.01" name="target1Multiplier" value={form.target1Multiplier} onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white" />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">T2 Mult</label>
                  <input type="number" step="0.01" name="target2Multiplier" value={form.target2Multiplier} onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white" />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">T3 Mult</label>
                  <input type="number" step="0.01" name="target3Multiplier" value={form.target3Multiplier} onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white" />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Trail SL</label>
                  <input type="number" step="0.01" name="trailStopLoss" value={form.trailStopLoss} onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded px-3 py-2 text-white" />
                </div>
                <div className="flex items-end gap-2">
                  <label className="flex items-center gap-2 text-slate-300">
                    <input type="checkbox" name="isDefault" checked={form.isDefault} onChange={handleChange} />
                    Default
                  </label>
                </div>
              </div>

              <button type="submit" className="w-full bg-brand-accent text-white py-2 rounded-lg mt-4">
                Save
              </button>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}