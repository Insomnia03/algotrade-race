import { useAuth } from '../context/AuthContext';
import { User, Mail, Phone, Calendar, IndianRupee, ArrowLeft } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

export default function Profile() {
  const { user } = useAuth();
  const navigate = useNavigate();

  // Format Indian Currency
  const formatIndianCurrency = (value) => {
    if (!value) return "0";
    let number = value.toString().replace(/[^0-9]/g, "");
    if (!number) return "0";
    let lastThree = number.substring(number.length - 3);
    let otherNumbers = number.substring(0, number.length - 3);
    if (otherNumbers !== '') lastThree = ',' + lastThree;
    return otherNumbers.replace(/\B(?=(\d{2})+(?!\d))/g, ",") + lastThree;
  };

  // Income Color Logic
  const getIncomeColor = (value) => {
    const num = parseFloat(value);
    if (!value || isNaN(num) || num < 10000) return "text-white";
    if (num >= 10000 && num < 100000) return "text-green-500 font-medium drop-shadow-[0_0_5px_rgba(34,197,94,0.6)]";
    if (num >= 100000 && num < 1000000) return "text-emerald-400 font-semibold drop-shadow-[0_0_8px_rgba(52,211,153,0.8)]";
    if (num >= 1000000) return "text-yellow-400 font-bold drop-shadow-[0_0_12px_rgba(250,204,21,0.9)]";
    return "text-white";
  };

  // Generation Tag Logic
  const getGenerationTag = (dateString) => {
    if (!dateString) return null;
    const date = new Date(dateString);
    const year = date.getFullYear();
    
    if (year <= 1964) return { label: "The Original Hustler", era: "Boomer", color: "text-blue-400" };
    if (year <= 1980) return { label: "The Independent Innovator", era: "Gen X", color: "text-purple-400" };
    if (year <= 1996) return { label: "The Digital Pioneer", era: "Millennial", color: "text-pink-400" };
    if (year <= 2012) return { label: "The Native Techie", era: "Gen Z", color: "text-cyan-400" };
    return { label: "The Future of Trading", era: "Gen Alpha", color: "text-yellow-400" };
  };

  const genTag = getGenerationTag(user?.dateOfBirth);

  return (
    <div className="max-w-3xl mx-auto space-y-6">
      <button 
        onClick={() => navigate('/dashboard')} 
        className="flex items-center gap-2 text-slate-400 hover:text-white transition"
      >
        <ArrowLeft size={18} /> Back to Dashboard
      </button>

      <div className="bg-brand-panel rounded-2xl border border-slate-700 overflow-hidden shadow-xl">
        {/* Header Banner */}
        <div className="bg-gradient-to-r from-blue-900 to-slate-900 h-32 relative">
          <div className="absolute -bottom-10 left-8 h-24 w-24 bg-brand-accent rounded-full border-4 border-brand-panel flex items-center justify-center text-4xl font-bold text-white shadow-lg">
            {user?.firstname?.charAt(0) || 'U'}
          </div>
        </div>

        <div className="p-8 pt-14">
          <div className="flex justify-between items-start mb-6">
            <div>
              <h1 className="text-3xl font-bold text-white">{user?.firstname} {user?.lastname}</h1>
              <p className="text-slate-400 mt-1">Member since 2026</p>
            </div>
            <span className="bg-brand-accent/20 text-brand-accent px-4 py-1.5 rounded-full text-sm font-bold tracking-wide border border-brand-accent/30">
              {user?.role || 'USER'}
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-6 mt-8">
            
            {/* Email */}
            <div className="bg-slate-900/50 p-4 rounded-xl border border-slate-700/50">
              <div className="flex items-center gap-3 text-slate-400 mb-1">
                <Mail size={16} /> <span className="text-xs font-medium uppercase tracking-wider">Email Address</span>
              </div>
              <p className="text-white font-medium pl-7">{user?.email}</p>
            </div>

            {/* Phone */}
            <div className="bg-slate-900/50 p-4 rounded-xl border border-slate-700/50">
              <div className="flex items-center gap-3 text-slate-400 mb-1">
                <Phone size={16} /> <span className="text-xs font-medium uppercase tracking-wider">Phone Number</span>
              </div>
              <p className="text-white font-medium pl-7">{user?.phoneNumber}</p>
            </div>

            {/* DOB + Generation */}
            <div className="bg-slate-900/50 p-4 rounded-xl border border-slate-700/50">
              <div className="flex items-center gap-3 text-slate-400 mb-1">
                <Calendar size={16} /> <span className="text-xs font-medium uppercase tracking-wider">Date of Birth</span>
              </div>
              <p className="text-white font-medium pl-7">
                {user?.dateOfBirth ? new Date(user.dateOfBirth).toLocaleDateString('en-GB') : 'N/A'}
              </p>
              {genTag && (
                <p className={`text-xs mt-2 ml-7 font-medium ${genTag.color}`}>
                  {genTag.era} — {genTag.label}
                </p>
              )}
            </div>

            {/* Annual Savings */}
            <div className="bg-slate-900/50 p-4 rounded-xl border border-slate-700/50">
              <div className="flex items-center gap-3 text-slate-400 mb-1">
                <IndianRupee size={16} /> <span className="text-xs font-medium uppercase tracking-wider">Annual Savings</span>
              </div>
              <p className={`font-bold pl-7 text-xl transition-colors duration-500 ${getIncomeColor(user?.annualIncome)}`}>
                ₹{formatIndianCurrency(user?.annualIncome)}
              </p>
            </div>

          </div>
        </div>
      </div>
    </div>
  );
}