import { AuroraBackground } from '../components/AuroraBackground';
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export const Privacy = () => {
  return (
    <div className="min-h-screen p-6">
      <AuroraBackground />
      <div className="max-w-4xl mx-auto relative z-10">
        <Link to="/" className="flex items-center gap-2 text-white/60 hover:text-white mb-6">
          <ArrowLeft className="w-5 h-5" />
          Back
        </Link>
        <div className="glass p-8 rounded-4xl">
          <h1 className="text-4xl font-bold mb-2">Privacy Policy</h1>
          <p className="text-xs text-white/50 mb-6">Policy version: 2026-11-v1</p>
          <div className="prose prose-invert max-w-none space-y-4 text-white/80">
            <p>
              GoldenHour connects blood donors with hospitals in need. We take your privacy seriously.
            </p>
            <h2 className="text-2xl font-bold text-white mt-6 mb-3">Data Collection</h2>
            <p>
              We collect personal information including name, email, phone, blood type, and location 
              (with your consent) to facilitate blood donation matching.
            </p>
            <h2 className="text-2xl font-bold text-white mt-6 mb-3">Data Usage</h2>
            <p>
              Your data is used solely for matching donors with requests. We never sell your information 
              to third parties.
            </p>
            <h2 className="text-2xl font-bold text-white mt-6 mb-3">Location Privacy</h2>
            <p>
              Location data is only collected with your explicit consent and is used to find nearby 
              blood requests. You can revoke this permission at any time.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};