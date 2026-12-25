import { Navigate , Outlet } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export default function ProtectedRoute() {
    const {user , loading } = useAuth();

    // If we are still fetching the user profile , show a loader.
  if (loading) {
    return (
      <div className="min-h-screen bg-brand-dark p-8 animate-pulse">
        {/* Sidebar Skeleton */}
        <div className="flex gap-8 h-screen">
          <div className="w-64 bg-slate-800 rounded-xl h-full opacity-50"></div>
          <div className="flex-1 space-y-6">
            {/* Header Skeleton */}
            <div className="h-20 bg-slate-800 rounded-xl w-full opacity-50"></div>
            {/* Cards Skeleton */}
            <div className="grid grid-cols-3 gap-6">
              <div className="h-32 bg-slate-800 rounded-xl opacity-50"></div>
              <div className="h-32 bg-slate-800 rounded-xl opacity-50"></div>
              <div className="h-32 bg-slate-800 rounded-xl opacity-50"></div>
            </div>
            {/* Table Skeleton */}
            <div className="h-96 bg-slate-800 rounded-xl w-full opacity-50"></div>
          </div>
        </div>
      </div>
    );
  }

    // If user exists, show the child components (Dashboard).If not , redirect to login.
    return user ? <Outlet />: <Navigate to="/login" replace />;
    
}