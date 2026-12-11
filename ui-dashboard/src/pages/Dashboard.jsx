import { useSelector, useDispatch } from 'react-redux';
import { addSimulatedTrade, updateMarketPrices } from '../store/tradingSlice';
import { Activity, IndianRupee, List, Plus, RefreshCw } from 'lucide-react';

export default function Dashboard() {
  const dispatch = useDispatch();
  const { activePositions, totalPnl } = useSelector((state) => state.trading);

  return (
    <div className="space-y-6">
      <div className="flex justify-between items-center">
        <h1 className="text-2xl font-bold text-white">Trading Dashboard</h1>
        <div className="flex gap-3">
          <button 
            onClick={() => dispatch(updateMarketPrices())}
            className="flex items-center gap-2 bg-slate-700 hover:bg-slate-600 text-white px-4 py-2 rounded-lg transition"
          >
            <RefreshCw size={18} /> Refresh Prices
          </button>
          <button 
            onClick={() => dispatch(addSimulatedTrade())}
            className="flex items-center gap-2 bg-brand-accent hover:bg-blue-600 text-white px-4 py-2 rounded-lg transition shadow-lg shadow-blue-500/30"
          >
            <Plus size={18} /> Simulate Trade
          </button>
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="bg-brand-panel p-6 rounded-xl border border-slate-700">
          <div className="flex items-center justify-between">
            <h3 className="text-slate-400 text-sm font-medium">Total PnL</h3>
            <IndianRupee className="text-green-400" size={20} />
          </div>
          <p className={`text-3xl font-bold mt-2 ${(totalPnl || 0) >= 0 ? 'text-green-400' : 'text-red-400'}`}>
            ₹{(totalPnl || 0).toFixed(2)}
          </p>
        </div>

        <div className="bg-brand-panel p-6 rounded-xl border border-slate-700">
          <div className="flex items-center justify-between">
            <h3 className="text-slate-400 text-sm font-medium">Active Positions</h3>
            <List className="text-blue-400" size={20} />
          </div>
          <p className="text-3xl font-bold mt-2 text-white">{activePositions?.length || 0}</p>
        </div>

        <div className="bg-brand-panel p-6 rounded-xl border border-slate-700">
          <div className="flex items-center justify-between">
            <h3 className="text-slate-400 text-sm font-medium">Market Status</h3>
            <Activity className="text-green-400" size={20} />
          </div>
          <p className="text-3xl font-bold mt-2 text-green-400">OPEN</p>
        </div>
      </div>

      {/* Positions Table */}
      <div className="bg-brand-panel rounded-xl border border-slate-700 overflow-hidden">
        <table className="w-full text-left text-sm text-slate-300">
          <thead className="bg-slate-800 text-xs uppercase text-slate-400">
            <tr>
              <th className="px-6 py-4">Symbol</th>
              <th className="px-6 py-4">Qty</th>
              <th className="px-6 py-4">Entry</th>
              <th className="px-6 py-4">Current</th>
              <th className="px-6 py-4 text-right">PnL</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-700">
            {activePositions?.map((pos) => (
              <tr key={pos.id} className="hover:bg-slate-800/50 transition">
                <td className="px-6 py-4 font-medium text-white">{pos.symbol}</td>
                <td className="px-6 py-4">{pos.qty}</td>
                <td className="px-6 py-4">₹{(pos.entry || 0).toFixed(2)}</td>
                <td className="px-6 py-4">₹{(pos.current || 0).toFixed(2)}</td>
                <td className={`px-6 py-4 text-right font-bold ${(pos.pnl || 0) >= 0 ? 'text-green-400' : 'text-red-400'}`}>
                  {(pos.pnl || 0) >= 0 ? '+' : ''}₹{(pos.pnl || 0).toFixed(2)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}