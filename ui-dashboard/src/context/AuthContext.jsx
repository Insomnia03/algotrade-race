import { createContext , useState,useEffect,useContext } from "react";
import axiosClient from "../api/axiosClient";

const AuthContext = createContext(null);

export const AuthProvider = ({ children} ) => {
    const [user , setUser] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState(null);


    // Check if user is already logged in on a page refresh
    useEffect(() => {
        const fetchUser = async () => {
            const token = localStorage.getItem('jwt_token');
            if (!token) {
                setLoading(false);
                return;
            }
            try {
                const response = await axiosClient.get('/api/auth/me');
                setUser(response.data);
            } catch (err) {
                localStorage.removeItem('jwt_token');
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
      // 1. Call Gateway
      const response = await axiosClient.post('/api/auth/authenticate', { email, password });
      
      // 2. Save Token
      localStorage.setItem('jwt_token', response.data.token);
      
      // 3. Fetch User Profile
      const userRes = await axiosClient.get('/api/auth/me');
      setUser(userRes.data);
      
      return true; // Success
    } catch (err) {
      // Clear token if it somehow got set
      localStorage.removeItem('jwt_token');
      setUser(null);
      
      // Set the error message
      setError(err.response?.data?.error || 'Invalid email or password');
      
      return false; // Failure
    }
  };

    // The Logout function
    const logout = () => {
        localStorage.removeItem('jwt_token');
        setUser(null);
        window.location.href ='/login';

    };

    return (
        <AuthContext.Provider value={{ user, login , logout, loading, error }}>
            {children}
        </AuthContext.Provider>
    );
};

export const useAuth = () => useContext(AuthContext);





















































// import { createContext,useState,useEffect,useContext, Children } from "react";
// import axiosClient from "../api/axiosClient";

// const AuthContext = createContext(null);

// export const AuthProvider = ({ children }) => {
//     const [user , setUser] = useState(null);
//     const [loading , setLoading] = useState(true);
//     const [error, setError] = useState(null);

//     // check if user is already logged in (on page refresh)
//     useEffect(() => {
//         const fetchUser = async () => {
//             const token = localStorage.getItem('jwt_token');
//             if (!token) {
//                 setLoading(false);
//                 return;
//             }
//             try {
//                 const response = await axiosClient.get('/api/auth/me');
//                 setUser(response.data);
//             } catch (err) {
//                 localStorage.removeItem('jwt_token');
//                 setLoading(false);
//             } finally {
//                 setLoading(false);
//             }
//         };
//         fetchUser();
//     }, []);

//     const login = async (email , password) => {
//         setError(null);
//         try {
//             const response = await axiosClient.post('/api/auth/authenticate', {email , password});
//             localStorage.setItem('jwt_token' , response.data.token);
//             const userRes = await axiosClient.get('/api/auth/me');
//             setUser(userRes.data);
//             return true;
//         } catch (err) {
//             setError(err.response?.data?.error || 'Login failed');
//             return false;
//         }
//     };
    
//     const logout = () => {
//         localStorage.removeItem('jwt_token');
//         setUser(null);
//         window.location.href = '/login';
//     };

//     return (
//         <AuthContext.Provider value={{user , login , logout , loading , error }}>{children}</AuthContext.Provider>
//     );

// };

// export const useAuth =() => useContext(AuthContext);