import { motion } from 'framer-motion';
import { Wifi, WifiOff } from 'lucide-react';
import { useReducedMotionSafe, usePageVisible, DURATIONS, EASINGS } from '../motion';

export const ConnectionChip = ({ connected }) => {
  const reduced = useReducedMotionSafe();
  const visible = usePageVisible();
  const pulse = !reduced && visible;

  return (
    <motion.div
      initial={{ opacity: 0, y: reduced ? 0 : -10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.fast, ease: EASINGS.standard }}
      className={`fixed top-4 right-4 px-4 py-2 rounded-full flex items-center gap-2 text-sm font-semibold z-50 ${
        connected ? 'bg-teal/20 text-teal' : 'bg-gold/20 text-gold'
      }`}
    >
      {connected ? (
        <>
          <Wifi className="w-4 h-4" />
          <motion.span
            animate={pulse ? { opacity: [1, 0.5, 1] } : { opacity: 1 }}
            transition={pulse ? { duration: 2, repeat: Infinity, ease: 'easeInOut' } : { duration: DURATIONS.reduced }}
          >
            Live
          </motion.span>
        </>
      ) : (
        <>
          <WifiOff className="w-4 h-4" />
          <span>Reconnecting</span>
        </>
      )}
    </motion.div>
  );
};