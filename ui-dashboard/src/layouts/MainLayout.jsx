import { useAuth } from "../context/AuthContext";
import {
    LogOut,
    Gauge,
    ChartLine,
    TrendingUp,
    Radio,
    Shield,
    Filter,
    Plug,
    Database,
    History,
    Settings
} from 'lucide-react';
import { useNavigate, Outlet } from "react-router-dom";
import TopBar from "../components/TopBar";

export default function MainLayout() {
    const { user, logout } = useAuth();
    const navigate = useNavigate();

    const navButton = (label, path, Icon) => (
        <button
            onClick={() => navigate(path)}
            className="flex items-center gap-3 w-full p-3 rounded-lg text-slate-300 hover:bg-slate-700 hover:text-white transition"
        >
            <Icon size={18} /> {label}
        </button>
    );

    return (
        <div className="flex h-screen bg-brand-dark">
            <aside className="w-64 bg-brand-panel border-r border-slate-700 flex flex-col">
                <div className="p-6 border-b border-slate-700">
                    <h1
                        className="text-2xl font-bold text-brand-accent flex items-center gap-2 cursor-pointer"
                        onClick={() => navigate('/operations')}
                    >
                        <TrendingUp size={24} /> AlgoTrade
                    </h1>
                </div>

                <nav className="flex-1 p-4 space-y-1 overflow-y-auto">

                    <p className="px-3 pt-2 pb-1 text-[10px] uppercase tracking-wider text-slate-500">Operations</p>
                    {navButton('Operations', '/operations', Gauge)}
                    {navButton('Dashboard', '/dashboard', ChartLine)}
                    {navButton('Active Trades', '/active-trades', TrendingUp)}
                    {navButton('Signals', '/signals', Radio)}

                    <p className="px-3 pt-4 pb-1 text-[10px] uppercase tracking-wider text-slate-500">Strategy</p>
                    {navButton('Risk Profiles', '/strategy/risk-profiles', Shield)}
                    {navButton('Filters', '/strategy/filters', Filter)}

                    <p className="px-3 pt-4 pb-1 text-[10px] uppercase tracking-wider text-slate-500">Data</p>
                    {navButton('Brokers', '/data/brokers', Plug)}
                    {navButton('Universe', '/data/universe', Database)}

                    <p className="px-3 pt-4 pb-1 text-[10px] uppercase tracking-wider text-slate-500">History</p>
                    {navButton('Audit', '/history/audit', History)}

                    <div className="pt-4">
                        {navButton('Settings', '/settings', Settings)}
                    </div>
                </nav>
            </aside>

            <div className="flex-1 flex flex-col">
                <TopBar />
                <header className="h-16 bg-brand-panel border-b border-slate-700 flex items-center justify-end px-6">
                    <div className="flex items-center gap-4">
                        <button
                            onClick={() => navigate('/profile')}
                            className="flex items-center gap-4 hover:bg-slate-800/50 p-2 rounded-xl transition-colors cursor-pointer"
                            title="View Profile"
                        >
                            <div className="text-right hidden sm:block">
                                <p className="text-sm font-medium text-white">
                                    {user?.firstname} {user?.lastname}
                                </p>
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

                <main className="flex-1 p-8 overflow-auto">
                    <Outlet />
                </main>
            </div>
        </div>
    );
}