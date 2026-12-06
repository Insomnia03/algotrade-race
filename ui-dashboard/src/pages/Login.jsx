import { useState } from "react";
import { useAuth } from "../context/AuthContext";
import { useNavigate } from "react-router-dom";

export default function Login() {
    const [email , setEmail] = useState('');
    const [password , setPassword] = useState('');
    const {login , error} = useAuth();
    const navigate = useNavigate();

    const handleSubmit = async (e) => {
        e.preventDefault();
        const success = await login(email, password);
        if (success) {
            navigate('/dashboard');

        }
    };

    return (
        <div className="min-h-screen flex items-center justify-center bg-brand-dark">
            <div className="bg-brand-panel p-8 rounded-lg shadow-lg w-96">
                <h2 className="text=2xl font-bold text-white mb-6 text-center">AlgoTrade Login</h2>
                {error && <div className="bg-red-500 p-2 rounded mb-4 text-sm">{error}</div>}
                <form onSubmit={handleSubmit} className="space-y-4">
                    <div>
                        <label className="block text-sm font-medium text-gray-300">Email</label>
                        <input type="email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        className="mt-1 block w-full rounded-md border=gray-600 bg-gray-800 text-white p-2 focus:border-brand-accent focus:rung-brand-accent" required
                        />
                    </div>
                    <div>
                        <label className="bloack text-sm font-medium text-gray-300">Password</label>
                        <input type="password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        className="mt-1 bloack w-full rounded-md border-gray-600 bg-gray-800 text-white p-2 focus:border-brand-accent focus:rung-brand-accent" required                       />
                    </div>
                    <button
                    type="submit"
                    className="w-full bg-brand-accent hover:bg-blue-600 text-white font-bold py-2 px-4 rounded transition duration-200"
                    >
                    Sign In</button>
                </form>
            </div>
        </div>

    );


}