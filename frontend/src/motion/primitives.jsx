import * as FramerMotion from 'framer-motion';
import { motion } from 'framer-motion';
import { useState, useRef, useId } from 'react';
import { Check } from 'lucide-react';
import { DURATIONS, EASINGS, SPRINGS } from './tokens';
import { useCountUp, useReducedMotionSafe, usePageVisible } from './hooks';
import { getPageTransition } from './variants';

/**
 * Wraps the entire router tree with Framer Motion reduced-motion policy.
 * Falls back cleanly when a test mocks framer-motion without MotionConfig.
 */
export function GoldenMotionProvider({ children }) {
  const Config = FramerMotion.MotionConfig;
  if (typeof Config === 'function') {
    return <Config reducedMotion="user">{children}</Config>;
  }
  return children;
}

/**
 * Lightweight page transition wrapper using GPU-only transform + opacity.
 */
export function PageTransition({ children, className = '' }) {
  const reduced = useReducedMotionSafe();
  const variants = getPageTransition(reduced);
  return (
    <motion.div
      initial={variants.initial}
      animate={variants.animate}
      exit={variants.exit}
      className={className}
    >
      {children}
    </motion.div>
  );
}

/**
 * Count-up numeric readout with optional suffix and completion micro-shimmer.
 */
export function CountUpNumber({ value, suffix = '', prefix = '', className = '' }) {
  const { value: animatedVal, completed } = useCountUp(value);
  return (
    <span className={`inline-flex items-baseline gap-1 ${className}`}>
      <span>{prefix}{animatedVal}{suffix}</span>
      {completed && Number(value) > 0 && (
        <span
          aria-hidden="true"
          className="inline-block w-1.5 h-1.5 rounded-full bg-gold/70 transition-opacity duration-300"
        />
      )}
    </span>
  );
}

/**
 * Tactile Blood-Drop SVG fill gauge with subtle squash-and-stretch on fill changes.
 */
export function BloodDropGauge({ filled = 0, total = 1, label = '' }) {
  const reduced = useReducedMotionSafe();
  const clipId = useId();
  const safeTotal = Math.max(1, Number(total) || 1);
  const ratio = Math.max(0, Math.min(1, Number(filled) / safeTotal));
  const percent = Math.round(ratio * 100);

  return (
    <div className="flex items-center gap-4" role="img" aria-label={label || `Blood fulfillment gauge: ${filled} of ${safeTotal} units (${percent}%)`}>
      <motion.div
        className="relative w-14 h-16 flex-shrink-0"
        initial={reduced || ratio <= 0 ? false : { scaleY: 1.06, scaleX: 0.95 }}
        animate={{ scaleY: 1, scaleX: 1 }}
        transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.squash}
        key={`drop-${filled}-${total}`}
      >
        <svg viewBox="0 0 48 60" className="w-full h-full overflow-visible">
          <defs>
            <clipPath id={clipId}>
              <path d="M24 3 C24 3 44 26 44 39 C44 50 35 57 24 57 C13 57 4 50 4 39 C4 26 24 3 24 3 Z" />
            </clipPath>
          </defs>
          <path
            d="M24 3 C24 3 44 26 44 39 C44 50 35 57 24 57 C13 57 4 50 4 39 C4 26 24 3 24 3 Z"
            fill="rgba(255,255,255,0.06)"
            stroke="rgba(255,45,85,0.45)"
            strokeWidth="2"
          />
          <g clipPath={`url(#${clipId})`}>
            <motion.rect
              x="0"
              y="0"
              width="48"
              height="60"
              fill={ratio >= 1 ? '#14B8A6' : '#FF2D55'}
              initial={{ scaleY: 0, opacity: 0.75 }}
              animate={{ scaleY: ratio, opacity: 0.92 }}
              transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.gentle}
              style={{ transformOrigin: '24px 57px' }}
            />
          </g>
        </svg>
        <span className="absolute inset-0 flex items-center justify-center pt-2 text-[11px] font-bold text-white drop-shadow">
          {percent}%
        </span>
      </motion.div>
      <div className="min-w-0">
        <p className="text-sm font-semibold text-white">
          {filled} of {safeTotal} donor{safeTotal === 1 ? '' : 's'}
        </p>
        <p className="text-xs text-white/60">
          {ratio >= 1 ? 'All slots committed' : `${safeTotal - filled} remaining`}
        </p>
      </div>
    </div>
  );
}

const LIFECYCLE_STATES = [
  { key: 'OPEN', label: 'Open' },
  { key: 'PARTIALLY_FILLED', label: 'Partially filled' },
  { key: 'FILLED', label: 'Filled' },
  { key: 'FULFILLED', label: 'Fulfilled' },
];

/**
 * Pose-to-pose animated request lifecycle diagram.
 */
export function RequestLifecycleDiagram({ currentStatus = 'OPEN' }) {
  const reduced = useReducedMotionSafe();
  const activeIdx = Math.max(
    0,
    LIFECYCLE_STATES.findIndex((s) => s.key === currentStatus)
  );

  return (
    <div className="flex flex-wrap items-center gap-2" aria-label="Request lifecycle stages">
      {LIFECYCLE_STATES.map((st, idx) => {
        const isActive = idx === activeIdx;
        const isPast = idx < activeIdx;
        return (
          <div key={st.key} className="flex items-center gap-2">
            <motion.span
              animate={{
                scale: isActive && !reduced ? 1.03 : 1,
                opacity: isPast || isActive ? 1 : 0.45,
              }}
              transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
              className={`px-3 py-1 rounded-full text-xs font-semibold border transition-colors ${
                isActive
                  ? 'bg-teal/20 border-teal text-teal'
                  : isPast
                  ? 'bg-white/10 border-white/20 text-white/80'
                  : 'bg-white/5 border-white/10 text-white/40'
              }`}
            >
              {st.label}
            </motion.span>
            {idx < LIFECYCLE_STATES.length - 1 && (
              <span className="text-white/25 text-xs" aria-hidden="true">→</span>
            )}
          </div>
        );
      })}
    </div>
  );
}

/**
 * Subtle ECG heartbeat line rendered next to CRITICAL request badges.
 * Becomes static under prefers-reduced-motion or when browser tab is hidden.
 */
export function EcgPulseBadge({ className = '' }) {
  const reduced = useReducedMotionSafe();
  const visible = usePageVisible();
  const animatePath = !reduced && visible;

  return (
    <span className={`inline-flex items-center gap-1 ${className}`} aria-hidden="true">
      <svg width="28" height="14" viewBox="0 0 28 14" fill="none">
        <motion.path
          d="M1 7 H7 L10 2 L14 12 L18 5 L21 7 H27"
          stroke="#FF2D55"
          strokeWidth="1.75"
          strokeLinecap="round"
          strokeLinejoin="round"
          initial={{ pathLength: 1, opacity: 0.9 }}
          animate={
            animatePath
              ? { opacity: [0.55, 1, 0.55] }
              : { opacity: 0.85 }
          }
          transition={
            animatePath
              ? { duration: 1.4, repeat: Infinity, ease: EASINGS.inOut }
              : { duration: DURATIONS.reduced }
          }
        />
      </svg>
    </span>
  );
}

/**
 * Calm clinical confirmation check moment (no confetti, no exclamation marks).
 */
export function SuccessMoment({ title, subtitle = '' }) {
  const reduced = useReducedMotionSafe();
  return (
    <motion.div
      initial={{ opacity: 0, scale: reduced ? 1 : 0.94 }}
      animate={{ opacity: 1, scale: 1 }}
      transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
      className="flex flex-col items-center text-center gap-2 py-2"
    >
      <div className="relative w-14 h-14 flex items-center justify-center">
        {!reduced && (
          <motion.span
            initial={{ scale: 0.7, opacity: 0.6 }}
            animate={{ scale: 1.45, opacity: 0 }}
            transition={{ duration: DURATIONS.slow, ease: EASINGS.standard }}
            className="absolute inset-0 rounded-full border-2 border-teal/50"
          />
        )}
        <div className="w-12 h-12 rounded-full bg-teal/20 border border-teal/40 flex items-center justify-center text-teal">
          <Check className="w-6 h-6" />
        </div>
      </div>
      {title && <p className="text-base font-bold text-white">{title}</p>}
      {subtitle && <p className="text-xs text-white/65 max-w-sm">{subtitle}</p>}
    </motion.div>
  );
}

/**
 * Subtle magnetic pointer pull strictly for marketing auth screens (Login / Register).
 */
export function MagneticCta({ children, className = '', onClick, type = 'button', disabled = false, ...rest }) {
  const reduced = useReducedMotionSafe();
  const ref = useRef(null);
  const [offset, setOffset] = useState({ x: 0, y: 0 });

  const handleMove = (e) => {
    if (reduced || disabled || !ref.current) return;
    const rect = ref.current.getBoundingClientRect();
    const dx = ((e.clientX - (rect.left + rect.width / 2)) / Math.max(1, rect.width)) * 8;
    const dy = ((e.clientY - (rect.top + rect.height / 2)) / Math.max(1, rect.height)) * 6;
    setOffset({ x: dx, y: dy });
  };

  return (
    <motion.button
      ref={ref}
      type={type}
      disabled={disabled}
      onClick={onClick}
      onMouseMove={handleMove}
      onMouseLeave={() => setOffset({ x: 0, y: 0 })}
      animate={reduced ? undefined : { x: offset.x, y: offset.y }}
      whileTap={reduced || disabled ? undefined : { scale: 0.97 }}
      transition={SPRINGS.snappy}
      className={className}
      {...rest}
    >
      {children}
    </motion.button>
  );
}
