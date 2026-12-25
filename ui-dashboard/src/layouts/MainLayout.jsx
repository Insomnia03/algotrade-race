import { useAuth } from "../context/AuthContext";
import { Activity, LogOut, Home, TrendingUp, History, Settings } from 'lucide-react';
import { useNavigate, Outlet } from "react-router-dom";

export default function MainLayout() {
    const {user , logout} = useAuth();
    const navigate = useNavigate();

    return (
        <div className="flex h-screen bg-brand-dark">
            <aside className="w-64 bg-brand-panel border-r border-slate-700 flex flex-col">
                <div className="p-6 border-b border-slate-700">
                    <h1 className="text-2xl font-bold text-brand-accent flex items-center gap-2 cursor-pointer" onClick={() => navigate('/dashboard')}>
                        <TrendingUp size={24} /> AlgoTrade
                    </h1>
                </div>
                <nav className="flex-1 p-4 space-y-2">
                    <button onClick={() => navigate('/dashboard')} className="flex items-center gap-3 w-full p-3 rounded-lg text-slate-300 hover:bg-slate-700 hover:text-white transition">
                        <Home size={20} /> Dashboard
                    </button>
                    <button className="flex items-center gap-3 w-full p-3 rounded-lg text-slate-300 hover:bg-slate-700 hover:text-white transition">
                        <TrendingUp size={20} /> Active Positions
                    </button>
                      {(user?.role === 'ADMIN' || user?.role === 'PREMIUM_USER') && (
            <button className="... text-yellow-400">
              <Activity size={20} /> Algo Trading
            </button>
          )}
                    <button className="flex items-center gap-3 w-full p-3 rounded-lg text-slate-300 hover:bg-slate-700 hover:text-white transition">
                        <History size={20} /> History
                    </button>
                    <button className="flex items-center gap-3 w-full p-3 rounded-lg text-slate-300 hover:bg-slate-700 hover:text-white transition">
                        <Settings size={20}/> Settings
                    </button>

                </nav>
            </aside>

            <div className="flex-1 flex flex-col">
                <header className="h-16 bg-brand-panel border-b border-slate-700 flex items-center justify-end px-6">
                              {/* Profile Corner */}
          <div className="flex items-center gap-4">
            
            {/* Make this clickable */}
            <button 
              onClick={() => navigate('/profile')}
              className="flex items-center gap-4 hover:bg-slate-800/50 p-2 rounded-xl transition-colors cursor-pointer"
              title="View Profile"
            >
              <div className="text-right hidden sm:block">
                <p className="text-sm font-medium text-white">{user?.firstname} {user?.lastname}</p>
                <p className="text-xs text-brand-accent font-semibold">{user?.role}</p>
              </div>
              <div className="h-10 w-10 bg-brand-accent rounded-full flex items-center justify-center text-white font-bold shadow-lg">
                {user?.firstname?.charAt(0) || 'U'}
              </div>
            </button>

            <button 
              onClick={logout}
              className="p-2 text-slate-400 hover:text-red-400 transition"
              title="Logout"
            >
              <LogOut size={20} />
            </button>
          </div>
                </header>
                <main className="flex-1 p-8 overflow-auto"> <Outlet />
                </main>
            </div>


        </div>
    );
}