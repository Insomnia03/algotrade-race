import { Navigate , Outlet } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export default function ProtectedRoute() {
    const {user , loading } = useAuth();

    // If we are still fetching the user profile , show a loader.
    if (loading) {
        return <div className="h-screen flex items-center justify-center text-white">Loading...</div>
    }

    // If user exists, show the child components (Dashboard).If not , redirect to login.
    return user ? <Outlet />: <Navigate to="/login" replace />;
    
}