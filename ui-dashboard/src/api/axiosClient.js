import axios from 'axios';
import toast from 'react-hot-toast';


const axiosClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  headers: { 'Content-Type': 'application/json' },
  withCredentials: true,
});

// Request Interceptor: Attach JWT
// axiosClient.interceptors.request.use(
//     (config) => {
//         const token = localStorage.getItem('jwt_token');
//         if (token) {
//             config.headers.Authorization= `Bearer ${token}`;

//         }
//         return config;
//     },
//     (error) => Promise.reject(error)
// );

// Response Interceptor: Handle 401 globally
// Response Interceptor: Handle 401 Unauthorized globally
axiosClient.interceptors.response.use(
  (response) => response,
    (error) => {
    if (error.response) {
      if (error.response.status === 401) {
        if (window.location.pathname !== '/login') {
          window.location.href = '/login';
        }
      } else {
        // Show a red toast for other errors
        const errorMsg = error.response.data?.error || error.response.data?.message || "An unexpected error occurred";
        toast.error(errorMsg, { style: { background: '#1e293b', color: '#fff' } });
      }
    }
    return Promise.reject(error);
  }
);

export default axiosClient;

































// import axios from 'axios';

// const axiosClient = axios.create({
//     baseURL: import.meta.env.VITE_API_BASE_URL,
//     headers: {
//         'Content-Type': 'application/json' ,
//     },
// });

// axiosClient.interceptors.request.use(
//     (config) => {
//         const token = localStorage.getItem('jwt_token');
//         if (token) {
//             config.headers.Authorization= `Bearer ${token}`;
//         }
//         return config;

//     },
//     (error) => Promise.reject(error)
// );

// axiosClient.interceptors.response.use(
//     (response) => response,
//     (error) => {
//         if (error.response && error.response.status === 401) {
//             localStorage.removeItem('jwt_token');
//             window.location.href ='/login';
//         }
//         return Promise.reject(error);
//     }
// );

// export default axiosClient;