import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { TrendingUp } from 'lucide-react';
import DatePicker from "react-datepicker";
import "react-datepicker/dist/react-datepicker.css";

export default function Register() {
  const [formData, setFormData] = useState({
    firstname: '',
    lastname: '',
    email: '',
    password: '',
    phoneNumber: '',
    annualIncome: ''
  });
  
  // Default to today's date
  const [dateOfBirth, setDateOfBirth] = useState(new Date());
  
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);
  const [showTag, setShowTag] = useState(false);
  const navigate = useNavigate();

  const handleChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  // 1. Function to format numbers with Indian commas (e.g., 10,00,000)
  const formatIndianCurrency = (value) => {
    if (!value) return "";
    let number = value.toString().replace(/[^0-9]/g, "");
    if (!number) return "";
    
    let lastThree = number.substring(number.length - 3);
    let otherNumbers = number.substring(0, number.length - 3);
    if (otherNumbers !== '') {
      lastThree = ',' + lastThree;
    }
    return otherNumbers.replace(/\B(?=(\d{2})+(?!\d))/g, ",") + lastThree;
  };

  // 2. Handle Income Change specifically
  const handleIncomeChange = (e) => {
    const rawValue = e.target.value.replace(/,/g, "");
    if (isNaN(rawValue)) return; 
    setFormData({ ...formData, annualIncome: rawValue });
  };

  // 3. The Color Logic based on the raw unformatted number
  const getIncomeColor = (value) => {
    const num = parseFloat(value);
    if (!value || isNaN(num)) return "text-white";
    
    if (num >= 10000 && num < 100000) return "text-green-500 font-medium drop-shadow-[0_0_5px_rgba(34,197,94,0.6)]";
    if (num >= 100000 && num < 1000000) return "text-emerald-400 font-semibold drop-shadow-[0_0_8px_rgba(52,211,153,0.8)]";
    if (num >= 1000000) return "text-yellow-400 font-bold drop-shadow-[0_0_12px_rgba(250,204,21,0.9)]";
    
    return "text-white";
  };

  // 4. Generation Tag Logic (with Age Check)
  const getGenerationTag = (date) => {
    if (!date) return null;
    
    const today = new Date();
    let age = today.getFullYear() - date.getFullYear();
    const m = today.getMonth() - date.getMonth();
    if (m < 0 || (m === 0 && today.getDate() < date.getDate())) {
        age--;
    }

    // Don't show anything if they are under 10
    if (age < 10) return null;

    const year = date.getFullYear();
    if (year <= 1964) return { label: "The Original Hustler", era: "Boomer", color: "text-blue-400" };
    if (year <= 1980) return { label: "The Independent Innovator", era: "Gen X", color: "text-purple-400" };
    if (year <= 1996) return { label: "The Digital Pioneer", era: "Millennial", color: "text-pink-400" };
    if (year <= 2012) return { label: "The Native Techie", era: "Gen Z", color: "text-cyan-400" };
    return { label: "The Future of Trading", era: "Gen Alpha", color: "text-yellow-400" };
  };

  const genTag = getGenerationTag(dateOfBirth);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    
    try {
      const payload = {
        ...formData,
        dateOfBirth: dateOfBirth ? dateOfBirth.toISOString().split('T')[0] : null, 
        annualIncome: parseFloat(formData.annualIncome) || 0 
      };
      
      await axiosClient.post('/api/auth/register', payload);
      navigate('/login');
    } catch (err) {
      console.error("Registration Error:", err.response?.data);
      if (err.response?.data) {
        const errorMessages = Object.values(err.response.data).join(", ");
        setError(errorMessages || "Registration failed.");
      } else {
        setError("Network error. Is the API Gateway running?");
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-brand-dark to-slate-900 py-10">
      <div className="bg-brand-panel p-8 rounded-2xl shadow-2xl border border-slate-700 w-full max-w-md">
        
        <div className="flex flex-col items-center mb-6">
          <TrendingUp size={32} className="text-brand-accent mb-2" />
          <h2 className="text-2xl font-bold text-white">Create an Account</h2>
          <p className="text-slate-400 text-sm mt-1">Join the AlgoTrade platform</p>
        </div>
        
        {error && <div className="bg-red-500/10 border border-red-500 text-red-500 p-3 rounded-lg mb-4 text-sm">{error}</div>}

        <form onSubmit={handleSubmit} className="space-y-4">
          
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-medium text-slate-400 mb-1">First Name</label>
              <input name="firstname" placeholder="John" onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded-lg px-4 py-2 text-white focus:border-brand-accent focus:outline-none" required />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-400 mb-1">Last Name</label>
              <input name="lastname" placeholder="Doe" onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded-lg px-4 py-2 text-white focus:border-brand-accent focus:outline-none" required />
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">Email Address</label>
            <input name="email" type="email" placeholder="john@example.com" onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded-lg px-4 py-2 text-white focus:border-brand-accent focus:outline-none" required />
          </div>
          
          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">Password</label>
            <input name="password" type="password" placeholder="Min 8 characters" onChange={handleChange} className="w-full bg-slate-900 border border-slate-700 rounded-lg px-4 py-2 text-white focus:border-brand-accent focus:outline-none" required minLength={8} />
          </div>
          
          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">Phone Number</label>
            <div className="flex items-center bg-slate-900 border border-slate-700 rounded-lg focus-within:border-brand-accent transition-colors">
              <span className="pl-4 pr-2 text-slate-400 font-medium select-none">+91</span>
              <input 
                name="phoneNumber" 
                type="tel" 
                placeholder="9876543210" 
                onChange={handleChange} 
                className="w-full bg-transparent py-2 pr-4 text-white focus:outline-none"
                maxLength={10}
                pattern="[0-9]{10}"
                title="10 digit mobile number"
                required 
              />
            </div>
          </div>
          
          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">Date of Birth</label>
            <DatePicker
  selected={dateOfBirth}
  onChange={(date) => {
    setDateOfBirth(date);
    setShowTag(false);
  }}
  onCalendarClose={() => setShowTag(true)}
  dateFormat="dd/MM/yyyy"
  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-4 py-2 text-white focus:border-brand-accent focus:outline-none cursor-pointer"
  wrapperClassName="w-full"
  showMonthDropdown={false}
  showYearDropdown={false}
  yearRange="1950:2024"
/>
           
                       {/* The Generational Tag - Only shows after closing the calendar */}
            {showTag && genTag && (
              <p className={`text-xs mt-2 font-medium ${genTag.color} animate-pulse`}>
                {genTag.era} — {genTag.label}
              </p>
            )}
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">Annual Savings (₹)</label>
            <input 
              name="annualIncome" 
              type="text" 
              placeholder="e.g. 50,000" 
              value={formatIndianCurrency(formData.annualIncome)} 
              onChange={handleIncomeChange} 
              className={`w-full bg-slate-900 border border-slate-700 rounded-lg px-4 py-2 focus:border-brand-accent focus:outline-none transition-colors duration-500 ${getIncomeColor(formData.annualIncome)}`}
              required 
            />
            
            {/* 10k Milestone */}
            {parseFloat(formData.annualIncome) >= 10000 && parseFloat(formData.annualIncome) < 100000 && (
              <p className="text-green-500 text-xs mt-2 animate-pulse drop-shadow-[0_0_5px_rgba(34,197,94,0.6)]">
                Great start! Saving is the first step to wealth. 🚀
              </p>
            )}
            
            {/* 1 Lakh Milestone */}
            {parseFloat(formData.annualIncome) >= 100000 && parseFloat(formData.annualIncome) < 1000000 && (
              <p className="text-emerald-400 text-xs mt-2 animate-pulse drop-shadow-[0_0_8px_rgba(52,211,153,0.8)]">
                Impressive! You've built a solid financial foundation. 💼
              </p>
            )}

            {/* 10 Lakhs Milestone */}
            {parseFloat(formData.annualIncome) >= 1000000 && (
              <p className="text-yellow-400 text-xs mt-2 animate-pulse drop-shadow-[0_0_12px_rgba(250,204,21,0.9)]">
                Incredible! You are in the top tier of savers. 🏆
              </p>
            )}
          </div>
          
          <button 
            type="submit" 
            disabled={loading}
            className="w-full bg-brand-accent hover:bg-blue-600 text-white font-semibold py-3 rounded-lg transition disabled:opacity-50 mt-4 shadow-lg shadow-blue-500/20"
          >
            {loading ? 'Registering...' : 'Create Account'}
          </button>
        </form>
        
        <p className="mt-6 text-center text-sm text-slate-400">
          Already have an account? <Link to="/login" className="text-brand-accent hover:underline font-medium">Login</Link>
        </p>
      </div>
    </div>
  );
}