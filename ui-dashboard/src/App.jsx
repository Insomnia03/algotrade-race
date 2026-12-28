import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import Login from './pages/Login';
import Register from './pages/Register'; // <--- Import Register
import { Toaster } from 'react-hot-toast';
import ProtectedRoute from './components/ProtectedRoute';
import { lazy, Suspense } from 'react';
// import Operations from './pages/Operations';

const Dashboard = lazy(() => import('./pages/Dashboard'));
const Profile = lazy(() => import('./pages/Profile'));
const MainLayout = lazy(() => import('./layouts/MainLayout'));
const ActiveTrades = lazy(() => import('./pages/ActiveTrades'));
const Signals = lazy(() => import('./pages/Signals'));
const Operations = lazy(() => import('./pages/Operations')); // <--- Import Operations
const RiskProfiles = lazy(() => import('./pages/RiskProfiles'));
const Filters = lazy(() => import('./pages/Filters'));
const Brokers = lazy(() => import('./pages/Brokers'));
const Universe = lazy(() => import('./pages/Universe'));
const Audit = lazy(() => import('./pages/Audit'));
const Settings = lazy(() => import('./pages/Settings'));

function App() {
  return (
    <BrowserRouter>
      <Toaster position="top-right" />
      <Suspense fallback={<div className="h-screen bg-brand-dark flex items-center justify-center text-white">Loading...</div>}>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          
          <Route element={<ProtectedRoute />}>
            <Route element={<MainLayout />}>
              
              <Route path="/profile" element={<Profile />} />
              
              <Route path="/dashboard" element={<Dashboard />} />
              <Route path="/active-trades" element={<ActiveTrades />} />
              <Route path="/signals" element={<Signals />} />
              <Route path="/operations" element={<Operations />} /> {/* <--- Add Operations route */}
              <Route path="/strategy/risk-profiles" element={<RiskProfiles />} />
              <Route path="/strategy/filters" element={<Filters />} />
              <Route path="/data/brokers" element={<Brokers />} />
              <Route path="/data/universe" element={<Universe />} />
              <Route path="/history/audit" element={<Audit />} />
              <Route path="/settings" element={<Settings />} />
            </Route>
          </Route>
          <Route path="/" element={<Navigate to="/login" replace />} />
        </Routes>
      </Suspense>
    </BrowserRouter>
  );
}

export default App;