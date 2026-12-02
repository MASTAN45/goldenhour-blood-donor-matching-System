import { useState, useEffect, useRef } from 'react';
import * as FramerMotion from 'framer-motion';
import { DURATIONS } from './tokens';

const REDUCED_QUERY = '(prefers-reduced-motion: reduce)';

// Module-level stable hook reference — resolved once at import time.
// If the test mock strips useReducedMotion, we fall back to () => false.
// Because this is a module-scope constant (not inside a component), it is
// not itself a hook; calling it inside a hook body is unconditional and
// Rules-of-Hooks compliant.
const _fmUseReducedMotion =
  typeof FramerMotion.useReducedMotion === 'function'
    ? FramerMotion.useReducedMotion
    : () => false;

/**
 * Returns true when prefers-reduced-motion is active (OS or Framer Motion setting).
 * Safely degrades in test environments with minimal framer-motion mocks.
 */
export function useReducedMotionSafe() {
  // Always called unconditionally — Rules-of-Hooks compliant.
  // _fmUseReducedMotion is resolved at module scope (never inside a component),
  // so this call site is always reached in every render.
  const fmReduced = _fmUseReducedMotion();

  const [mediaReduced, setMediaReduced] = useState(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return false;
    }
    return Boolean(window.matchMedia(REDUCED_QUERY)?.matches);
  });

  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return undefined;
    }
    const mql = window.matchMedia(REDUCED_QUERY);
    if (!mql) return undefined;
    const sync = () => setMediaReduced(Boolean(mql.matches));
    sync();
    if (typeof mql.addEventListener === 'function') {
      mql.addEventListener('change', sync);
      return () => mql.removeEventListener('change', sync);
    }
    if (typeof mql.addListener === 'function') {
      mql.addListener(sync);
      return () => mql.removeListener(sync);
    }
    return undefined;
  }, []);

  return Boolean(fmReduced || mediaReduced);
}

/**
 * Tracks browser tab visibility so infinite ambient loops pause while tab is hidden.
 */
export function usePageVisible() {
  const [visible, setVisible] = useState(() =>
    typeof document === 'undefined' ? true : !document.hidden
  );

  useEffect(() => {
    if (typeof document === 'undefined') return undefined;
    const handleVisibility = () => setVisible(!document.hidden);
    document.addEventListener('visibilitychange', handleVisibility);
    return () => document.removeEventListener('visibilitychange', handleVisibility);
  }, []);

  return visible;
}

/**
 * Smooth numeric counter with optional 1% follow-through overshoot & settle.
 * Snaps immediately to the target under prefers-reduced-motion.
 */
export function useCountUp(target, { durationMs = 460, decimals = 0, overshoot = 0.01 } = {}) {
  const reduced = useReducedMotionSafe();
  const numericTarget = Number(target);
  const safeTarget = Number.isFinite(numericTarget) ? numericTarget : 0;

  const [displayValue, setDisplayValue] = useState(safeTarget);
  const [completed, setCompleted] = useState(reduced);
  const prevTargetRef = useRef(safeTarget);

  useEffect(() => {
    if (reduced || typeof requestAnimationFrame === 'undefined' || safeTarget === 0) {
      setDisplayValue(safeTarget);
      setCompleted(true);
      prevTargetRef.current = safeTarget;
      return undefined;
    }

    const startVal = prevTargetRef.current === safeTarget ? 0 : prevTargetRef.current;
    prevTargetRef.current = safeTarget;
    setCompleted(false);

    const startTs = performance.now();
    const peakTarget = startVal + (safeTarget - startVal) * (1 + overshoot);
    let rafId = 0;
    let cancelled = false;

    const tick = (now) => {
      if (cancelled) return;
      const elapsed = now - startTs;
      const progress = Math.min(1, elapsed / Math.min(durationMs, 580));
      let next;
      if (progress < 0.8) {
        const t = progress / 0.8;
        const eased = 1 - Math.pow(1 - t, 3);
        next = startVal + (peakTarget - startVal) * eased;
      } else {
        const settleT = (progress - 0.8) / 0.2;
        next = peakTarget + (safeTarget - peakTarget) * settleT;
      }

      const factor = 10 ** decimals;
      setDisplayValue(Math.round(next * factor) / factor);

      if (progress < 1) {
        rafId = requestAnimationFrame(tick);
      } else {
        setDisplayValue(safeTarget);
        setCompleted(true);
      }
    };

    rafId = requestAnimationFrame(tick);
    return () => {
      cancelled = true;
      cancelAnimationFrame(rafId);
    };
  }, [safeTarget, durationMs, decimals, overshoot, reduced]);

  return { value: displayValue, completed };
}

/**
 * Reveal-once IntersectionObserver hook so off-screen elements never animate prematurely.
 */
export function useInViewReveal(threshold = 0.12) {
  const reduced = useReducedMotionSafe();
  const ref = useRef(null);
  const [inView, setInView] = useState(
    () => reduced || typeof IntersectionObserver === 'undefined'
  );

  useEffect(() => {
    if (reduced || inView || typeof IntersectionObserver === 'undefined') {
      setInView(true);
      return undefined;
    }
    const el = ref.current;
    if (!el) return undefined;

    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) {
          setInView(true);
          observer.disconnect();
        }
      },
      { threshold }
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [reduced, inView, threshold]);

  return {
    ref,
    inView,
    duration: reduced ? DURATIONS.reduced : DURATIONS.base,
  };
}
