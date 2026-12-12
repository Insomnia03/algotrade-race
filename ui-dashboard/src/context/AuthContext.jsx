import { createContext, useState, useEffect, useContext } from 'react';
import axiosClient from '../api/axiosClient';

const AuthContext = createContext(null);

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Check if user is already logged in (on page refresh)
  useEffect(() => {
    const fetchUser = async () => {
      try {
        const response = await axiosClient.get('/api/auth/me');
        setUser(response.data);
      } catch (err) {
        // If it fails on initial load, it just means there is no valid cookie.
        // We don't want to show an error message for this.
        setUser(null); 
      } finally {
        setLoading(false);
      }
    };
    fetchUser();
  }, []);

  // 2. The Login function
  const login = async (email, password) => {
    setError(null);
    try {
       await new Promise(resolve => setTimeout(resolve, 200)); 
      // 1. Send credentials. The browser will receive and save the cookie.
      await axiosClient.post('/api/auth/authenticate', { email, password });
      
      // 2. Fetch the profile. Thanks to the Vite proxy, the cookie will be sent automatically.
      const userRes = await axiosClient.get('/api/auth/me');
      setUser(userRes.data);
      return true;
    } catch (err) {
      setError(err.response?.data?.error || 'Invalid email or password');
      return false;
    }
  };

  const logout = async () => {
    try {
      // Tell the backend to clear the cookie
      await axiosClient.post('/api/auth/logout');
    } catch (err) {
      console.error("Logout failed", err);
    } finally {
      setUser(null);
      window.location.href = '/login';
    }
  };

  return (
    <AuthContext.Provider value={{ user, login, logout, loading, error }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => useContext(AuthContext);