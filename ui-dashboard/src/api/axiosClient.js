import axios from 'axios';

const axiosClient = axios.create({
    baseURL: import.meta.env.VITE_API_BASE_URL,
    headers: {'Content-Type': 'application/json' },

});

// Request Interceptor: Attach JWT
axiosClient.interceptors.request.use(
    (config) => {
        const token = localStorage.getItem('jwt_token');
        if (token) {
            config.headers.Authorization= `Bearer ${token}`;

        }
        return config;
    },
    (error) => Promise.reject(error)
);

// Response Interceptor: Handle 401 globally
axiosClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('jwt_token');
      // THIS LINE IS KICKING YOU OUT BEFORE YOU SEE THE ERROR!
      // window.location.href = '/login';  <--- COMMENT THIS OUT OR REMOVE IT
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