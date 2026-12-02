import { motion } from 'framer-motion';
import { AlertCircle } from 'lucide-react';
import { ChecklistItem } from './ChecklistItem';
import { useReducedMotionSafe, DURATIONS, EASINGS } from '../../motion';

export const OnboardingChecklist = ({ profile, onFix }) => {
  const reduced = useReducedMotionSafe();
  if (!profile || !profile.eligibilityIssues || profile.eligibilityIssues.length === 0) {
    return null;
  }

  const total = Math.max(1, profile.eligibilityIssues.length);
  const completed = 0;
  const ratio = Math.max(0, Math.min(1, completed / total));

  return (
    <motion.div 
      initial={{ opacity: 0, y: reduced ? 0 : -10 }} 
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.base, ease: EASINGS.standard }}
      className="glass p-6 rounded-3xl border-2 border-gold/50 mb-6"
    >
      <div className="flex items-start gap-4 mb-4">
        <div className="p-3 rounded-full bg-gold/20">
          <AlertCircle className="w-6 h-6 text-gold" />
        </div>
        <div className="flex-1">
          <h3 className="text-xl font-bold mb-2">Complete Your Profile</h3>
          <p className="text-sm text-white/60 mb-3">
            Complete these steps to start receiving blood requests near you
          </p>
          <div className="flex items-center gap-3 mb-4">
            <div className="flex-1 h-2 bg-white/10 rounded-full overflow-hidden">
              <motion.div
                initial={{ scaleX: 0 }}
                animate={{ scaleX: ratio }}
                transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.slow, ease: EASINGS.standard }}
                style={{ transformOrigin: 'left' }}
                className="w-full h-full bg-gold origin-left"
              />
            </div>
            <span className="text-sm font-semibold text-gold">{completed}/{total}</span>
          </div>
        </div>
      </div>

      <div className="space-y-3">
        {profile.eligibilityIssues.map((issue, index) => (
          <ChecklistItem key={index} issue={issue} onFix={onFix} />
        ))}
      </div>
    </motion.div>
  );
};