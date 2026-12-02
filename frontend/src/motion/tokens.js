/**
 * GoldenHour Motion Tokens — single source of truth for durations, easings, and springs.
 * Only transform and opacity properties should ever be animated.
 */

export const DURATIONS = Object.freeze({
  instant: 0.09,  // 90 ms — hover, toggle press, active indicator snap
  fast: 0.16,     // 160 ms — chips, tabs, menu popovers, micro-feedback
  base: 0.24,     // 240 ms — route crossfades, wizard steps, cards
  slow: 0.42,     // 420 ms — counters, SVG check/gauge draw-ins
  reduced: 0.11,  // <= 120 ms opacity-only fade when prefers-reduced-motion: reduce
});

export const EASINGS = Object.freeze({
  standard: [0.2, 0, 0, 1],
  emphasizedIn: [0.05, 0.7, 0.1, 1],
  emphasizedOut: [0.3, 0, 0.8, 0.15],
  inOut: [0.4, 0, 0.2, 1],
});

export const SPRINGS = Object.freeze({
  gentle: { type: 'spring', stiffness: 220, damping: 24, mass: 0.9 },
  snappy: { type: 'spring', stiffness: 420, damping: 30, mass: 0.8 },
  bouncy: { type: 'spring', stiffness: 360, damping: 18, mass: 0.85 },
  squash: { type: 'spring', stiffness: 520, damping: 20, mass: 0.7 },
});

export const FORBIDDEN_ANIMATED_PROPS = Object.freeze([
  'width',
  'height',
  'top',
  'left',
  'right',
  'bottom',
  'margin',
  'marginTop',
  'marginRight',
  'marginBottom',
  'marginLeft',
]);
