/**
 * Vitest Global Test Setup
 * Evaluated before test files load in each worker process.
 */

// 1. Configure React Act Environment before any React imports
globalThis.IS_REACT_ACT_ENVIRONMENT = true;

// 2. Polyfill window.matchMedia for JSDOM
if (typeof window !== 'undefined' && !window.matchMedia) {
  window.matchMedia = (query) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: () => {},
    removeListener: () => {},
    addEventListener: () => {},
    removeEventListener: () => {},
    dispatchEvent: () => false,
  });
}
