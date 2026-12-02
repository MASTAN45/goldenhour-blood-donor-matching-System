import { motion } from 'framer-motion';
import { useEffect, useState } from 'react';
import { useReducedMotionSafe, usePageVisible } from '../motion';

export const AuroraBackground = () => {
  const [theme] = useState(() => {
    if (typeof window === 'undefined') return 'dark';
    return localStorage.getItem('theme') || 'dark';
  });
  const reduced = useReducedMotionSafe();
  const visible = usePageVisible();
  const shouldDrift = !reduced && visible;

  useEffect(() => {
    if (typeof document !== 'undefined') {
      document.body.className = theme === 'light' ? 'light' : '';
    }
  }, [theme]);

  const blobs = [
    { color: theme === 'dark' ? 'bg-crimson/30' : 'bg-crimson/20', delay: 0, x: '20%', y: '30%' },
    { color: theme === 'dark' ? 'bg-magenta/25' : 'bg-magenta/15', delay: 2, x: '70%', y: '50%' },
    { color: theme === 'dark' ? 'bg-gold/20' : 'bg-gold/15', delay: 4, x: '40%', y: '70%' },
    { color: theme === 'dark' ? 'bg-teal/25' : 'bg-teal/15', delay: 6, x: '80%', y: '20%' },
  ];

  return (
    <div className="fixed inset-0 -z-10 overflow-hidden pointer-events-none" aria-hidden="true">
      {blobs.map((blob, i) => (
        <motion.div
          key={i}
          className={`absolute w-96 h-96 rounded-full blur-3xl ${blob.color}`}
          initial={{ scale: 1, opacity: 0.35 }}
          animate={
            shouldDrift
              ? { scale: [0.9, 1.15, 0.9], opacity: [0.28, 0.55, 0.28] }
              : { scale: 1, opacity: 0.35 }
          }
          transition={
            shouldDrift
              ? { duration: 20, repeat: Infinity, ease: 'easeInOut', delay: blob.delay }
              : { duration: 0.1 }
          }
          style={{ left: blob.x, top: blob.y }}
        />
      ))}
    </div>
  );
};
