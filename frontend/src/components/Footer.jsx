import { Link } from 'react-router-dom';
import { Heart } from 'lucide-react';

const SHOW_DEMO = import.meta.env.VITE_SHOW_DEMO_LOGINS === 'true';

export const Footer = () => {
  return (
    <footer className="border-t border-white/10 py-8 mt-12">
      <div className="max-w-7xl mx-auto px-6">
        <div className="flex flex-col md:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <Heart className="w-5 h-5 text-crimson" />
            <span className="font-semibold">GoldenHour</span>
          </div>
          <div className="flex flex-wrap gap-6 text-sm text-white/60">
            <Link to="/faq" className="hover:text-white transition-colors">FAQ</Link>
            <Link to="/eligibility" className="hover:text-white transition-colors">Eligibility</Link>
            <Link to="/privacy" className="hover:text-white transition-colors">Privacy</Link>
            <Link to="/terms" className="hover:text-white transition-colors">Terms</Link>
          </div>
        </div>
        <div className="mt-4 text-center text-xs text-white/40">
          <p className="mb-1">
            GoldenHour connects people and does not replace medical screening or official blood bank systems.
          </p>
          {SHOW_DEMO && (
            <p>Demo mode active - all data is synthetic for demonstration purposes only.</p>
          )}
        </div>
      </div>
    </footer>
  );
};
