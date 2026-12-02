import { DURATIONS, EASINGS, SPRINGS } from './tokens';

export function buildReducedFade(duration = DURATIONS.reduced) {
  return {
    initial: { opacity: 0 },
    animate: { opacity: 1, transition: { duration: Math.min(duration, DURATIONS.reduced), ease: EASINGS.standard } },
    exit: { opacity: 0, transition: { duration: Math.min(duration, DURATIONS.reduced), ease: EASINGS.standard } },
  };
}

export function getPageTransition(reduced = false) {
  if (reduced) return buildReducedFade();
  return {
    initial: { opacity: 0, y: 8 },
    animate: { opacity: 1, y: 0, transition: { duration: DURATIONS.base, ease: EASINGS.standard } },
    exit: { opacity: 0, y: -4, transition: { duration: DURATIONS.fast, ease: EASINGS.emphasizedOut } },
  };
}

export function getStepSlideVariants(direction = 1, reduced = false) {
  if (reduced) return buildReducedFade();
  const offset = direction >= 0 ? 18 : -18;
  return {
    initial: { opacity: 0, x: offset },
    animate: { opacity: 1, x: 0, transition: { duration: DURATIONS.base, ease: EASINGS.standard } },
    exit: { opacity: 0, x: -offset, transition: { duration: DURATIONS.fast, ease: EASINGS.emphasizedOut } },
  };
}

export function getModalBackdropVariants(reduced = false) {
  return {
    initial: { opacity: 0 },
    animate: { opacity: 1, transition: { duration: reduced ? DURATIONS.reduced : DURATIONS.fast, ease: EASINGS.standard } },
    exit: { opacity: 0, transition: { duration: reduced ? DURATIONS.reduced : DURATIONS.instant, ease: EASINGS.emphasizedOut } },
  };
}

export function getModalLiftVariants(reduced = false) {
  if (reduced) return buildReducedFade();
  return {
    initial: { opacity: 0, y: 10, scale: 0.97 },
    animate: { opacity: 1, y: 0, scale: 1, transition: { duration: DURATIONS.base, ease: EASINGS.emphasizedIn } },
    exit: { opacity: 0, y: 6, scale: 0.98, transition: { duration: DURATIONS.fast, ease: EASINGS.emphasizedOut } },
  };
}

export function getToastArcVariants(reduced = false) {
  if (reduced) return buildReducedFade();
  return {
    initial: { opacity: 0, x: 64, y: 8, scale: 0.96 },
    animate: {
      opacity: 1,
      x: [-4, 0],
      y: [-3, 0],
      scale: 1,
      transition: { duration: DURATIONS.base, ease: EASINGS.standard },
    },
    exit: {
      opacity: 0,
      x: 48,
      scale: 0.96,
      transition: { duration: DURATIONS.fast, ease: EASINGS.emphasizedOut },
    },
  };
}

export function getDrawerSlideVariants(reduced = false) {
  if (reduced) return buildReducedFade();
  return {
    initial: { opacity: 0, x: 24 },
    animate: { opacity: 1, x: 0, transition: { duration: DURATIONS.base, ease: EASINGS.standard } },
    exit: { opacity: 0, x: 24, transition: { duration: DURATIONS.fast, ease: EASINGS.emphasizedOut } },
  };
}

export function getListItemVariants(index = 0, reduced = false) {
  if (reduced) return buildReducedFade();
  const cappedDelay = Math.min(index, 8) * 0.035;
  return {
    initial: { opacity: 0, y: 12, scale: 0.99 },
    animate: {
      opacity: 1,
      y: 0,
      scale: 1,
      transition: {
        delay: cappedDelay,
        duration: DURATIONS.base,
        ease: EASINGS.standard,
      },
    },
  };
}

export function getPopoverUpVariants(reduced = false) {
  if (reduced) return buildReducedFade();
  return {
    initial: { opacity: 0, y: 10, scale: 0.97 },
    animate: { opacity: 1, y: 0, scale: 1, transition: SPRINGS.snappy },
    exit: { opacity: 0, y: 6, scale: 0.98, transition: { duration: DURATIONS.instant, ease: EASINGS.emphasizedOut } },
  };
}

export function getShakeKeyframes(reduced = false) {
  if (reduced) return undefined;
  return {
    x: [0, -6, 6, -4, 4, 0],
    transition: { duration: 0.34, ease: EASINGS.standard },
  };
}

export function getImmediateInteractiveProps(reduced = false, { enablePress = true } = {}) {
  if (reduced || !enablePress) return {};
  return {
    whileTap: { scale: 0.97 },
    transition: { duration: DURATIONS.instant, ease: EASINGS.standard },
  };
}
