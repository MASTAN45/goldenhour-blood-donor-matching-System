import { motion } from 'framer-motion';
import { DURATIONS, EASINGS, useReducedMotionSafe } from '../../motion';

export const ProgressRing = ({ value, max }) => {
  const reduced = useReducedMotionSafe();
  const safeMax = Math.max(1, Number(max) || 1);
  const percentage = Math.min(100, Math.max(0, (value / safeMax) * 100));
  const circumference = 2 * Math.PI * 60;
  const offset = circumference - (percentage / 100) * circumference;

  return (
    <div className="relative w-40 h-40">
      <svg className="w-full h-full transform -rotate-90">
        <circle
          cx="80"
          cy="80"
          r="60"
          stroke="currentColor"
          strokeWidth="12"
          fill="none"
          className="text-white/10"
        />
        <motion.circle
          cx="80"
          cy="80"
          r="60"
          stroke="currentColor"
          strokeWidth="12"
          fill="none"
          strokeDasharray={circumference}
          strokeDashoffset={offset}
          strokeLinecap="round"
          className="text-teal"
          initial={{ strokeDashoffset: reduced ? offset : circumference }}
          animate={{ strokeDashoffset: offset }}
          transition={reduced ? { duration: DURATIONS.reduced } : { duration: DURATIONS.slow, ease: EASINGS.standard }}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-4xl font-bold">{value}</span>
        <span className="text-white/60">/ {max}</span>
      </div>
    </div>
  );
};