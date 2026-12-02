import { AuroraBackground } from '../components/AuroraBackground';
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export const Terms = () => {
  return (
    <div className="min-h-screen p-6">
      <AuroraBackground />
      <div className="max-w-4xl mx-auto relative z-10">
        <Link to="/" className="flex items-center gap-2 text-white/60 hover:text-white mb-6">
          <ArrowLeft className="w-5 h-5" />
          Back
        </Link>
        <div className="glass p-8 rounded-4xl">
          <h1 className="text-4xl font-bold mb-6">Terms of Service</h1>
          <div className="prose prose-invert max-w-none space-y-4 text-white/80">
            <p>
              By using GoldenHour, you agree to these terms.
            </p>
            <h2 className="text-2xl font-bold text-white mt-6 mb-3">Service Description</h2>
            <p>
              GoldenHour is a platform that connects blood donors with hospitals. It does not replace 
              professional medical screening or official blood bank systems.
            </p>
            <h2 className="text-2xl font-bold text-white mt-6 mb-3">User Responsibilities</h2>
            <p>
              Donors must provide accurate health information. Hospitals must verify all donors 
              through proper medical screening before accepting donations.
            </p>
            <h2 className="text-2xl font-bold text-white mt-6 mb-3">Disclaimer</h2>
            <p>
              GoldenHour facilitates connections but does not guarantee donation outcomes. All medical 
              decisions remain with qualified healthcare professionals.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};