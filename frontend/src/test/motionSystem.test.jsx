import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import React from 'react';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  DURATIONS,
  EASINGS,
  SPRINGS,
  FORBIDDEN_ANIMATED_PROPS,
  useReducedMotionSafe,
  usePageVisible,
  useCountUp,
  useInViewReveal,
  BloodDropGauge,
  RequestLifecycleDiagram,
  SuccessMoment,
} from '../motion';
import { AuroraBackground } from '../components/AuroraBackground';
import { DonorRow } from '../components/tracker/DonorRow';
import { Login } from '../pages/Login';
import { ToastProvider } from '../components/Toast';
import { AuthProvider } from '../context/AuthContext';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const frontendSrcRoot = path.resolve(__dirname, '..');

function collectSourceFiles(dir) {
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      if (entry.name !== 'test' && entry.name !== '__tests__') {
        results.push(...collectSourceFiles(full));
      }
    } else if (/\.(js|jsx|css)$/i.test(entry.name) && !/\.(test|spec)\./i.test(entry.name)) {
      results.push(full);
    }
  }
  return results;
}

describe('GoldenHour Motion System & Clinical Interaction Contracts', () => {
  const originalMatchMedia = window.matchMedia;

  beforeEach(() => {
    vi.clearAllMocks();
    Object.defineProperty(document, 'hidden', { value: false, configurable: true });
    window.matchMedia = vi.fn().mockImplementation((query) => ({
      matches: false,
      media: query,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
      addListener: vi.fn(),
      removeListener: vi.fn(),
    }));
  });

  afterEach(() => {
    cleanup();
    window.matchMedia = originalMatchMedia;
  });

  it('defines canonical motion tokens, easings, and springs within budget (<= 600 ms transitions)', () => {
    expect(DURATIONS.instant).toBe(0.09);
    expect(DURATIONS.fast).toBe(0.16);
    expect(DURATIONS.base).toBe(0.24);
    expect(DURATIONS.slow).toBe(0.42);
    expect(DURATIONS.reduced).toBeLessThanOrEqual(0.12);
    expect(EASINGS.standard).toEqual([0.2, 0, 0, 1]);
    expect(SPRINGS.gentle.stiffness).toBeGreaterThan(150);
    expect(SPRINGS.snappy.stiffness).toBeGreaterThan(SPRINGS.gentle.stiffness);
    expect(SPRINGS.bouncy.damping).toBeLessThan(SPRINGS.snappy.damping);
    expect(FORBIDDEN_ANIMATED_PROPS).toContain('width');
    expect(FORBIDDEN_ANIMATED_PROPS).toContain('margin');
  });

  it('enforces zero forbidden animated layout properties (width, height, top, left, margin) across all components', () => {
    const ALLOW_LIST = [];
    const files = collectSourceFiles(frontendSrcRoot);
    const propRegex = /\b(?:initial|animate|exit|whileHover|whileTap)\s*=\s*\{\s*\{([^}]+)\}\s*\}/gs;
    const forbiddenKeyRegex = /\b(width|height|top|left|right|bottom|margin(?:Top|Right|Bottom|Left)?)\s*:/;
    const keyframeBlockRegex = /@keyframes\s+[A-Za-z0-9_-]+\s*\{([\s\S]*?)\}/g;

    const violations = [];
    for (const filePath of files) {
      const rel = path.relative(frontendSrcRoot, filePath).replace(/\\/g, '/');
      if (ALLOW_LIST.includes(rel)) continue;
      const content = fs.readFileSync(filePath, 'utf8');

      for (const m of content.matchAll(propRegex)) {
        const keyHit = forbiddenKeyRegex.exec(m[1]);
        if (keyHit) {
          violations.push(`${rel}: forbidden motion property "${keyHit[1]}"`);
        }
      }

      if (rel.endsWith('.css')) {
        for (const kf of content.matchAll(keyframeBlockRegex)) {
          const cssHit = forbiddenKeyRegex.exec(kf[1]);
          if (cssHit) {
            violations.push(`${rel}: forbidden @keyframes property "${cssHit[1]}"`);
          }
        }
      }
    }
    expect(violations).toEqual([]);
  });

  it('honors prefers-reduced-motion: disables continuous loops and keeps opacity fades <= 120 ms', () => {
    window.matchMedia = vi.fn().mockImplementation((query) => ({
      matches: query.includes('prefers-reduced-motion'),
      media: query,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    }));

    function Probe() {
      const reduced = useReducedMotionSafe();
      const counter = useCountUp(85);
      const reveal = useInViewReveal();
      return (
        <div>
          <span data-testid="reduced-flag">{String(reduced)}</span>
          <span data-testid="counter-val">{counter.value}</span>
          <span data-testid="reveal-dur">{reveal.duration}</span>
        </div>
      );
    }

    const view = render(
      <div>
        <Probe />
        <AuroraBackground />
        <BloodDropGauge filled={2} total={3} />
        <RequestLifecycleDiagram currentStatus="PARTIALLY_FILLED" />
        <SuccessMoment title="Confirmed" subtitle="Donation recorded" />
      </div>
    );

    expect(screen.getByTestId('reduced-flag').textContent).toBe('true');
    expect(screen.getByTestId('counter-val').textContent).toBe('85');
    expect(Number(screen.getByTestId('reveal-dur').textContent)).toBeLessThanOrEqual(0.12);
    expect(view.container.querySelectorAll('.animate-pulse, .animate-bounce, .animate-pulse-slow').length).toBe(0);
    expect(screen.getByText('Partially filled')).toBeTruthy();
    expect(screen.getByText('Confirmed')).toBeTruthy();
  });

  it('pauses page-visibility ambient hooks when document.hidden becomes true', () => {
    function VisibilityProbe() {
      const visible = usePageVisible();
      return <span data-testid="visible-flag">{String(visible)}</span>;
    }
    render(<VisibilityProbe />);
    expect(screen.getByTestId('visible-flag').textContent).toBe('true');

    Object.defineProperty(document, 'hidden', { value: true, configurable: true });
    fireEvent(document, new Event('visibilitychange'));
    expect(screen.getByTestId('visible-flag').textContent).toBe('false');
  });

  it('renders Confirm donation and Sign In with zero blocking delay and triggers within one frame', () => {
    let triggeredAt = 0;
    const fetchMock = vi.fn(async () => {
      triggeredAt = performance.now();
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({}),
      };
    });
    globalThis.fetch = fetchMock;

    render(
      <ToastProvider>
        <DonorRow
          response={{
            responseId: 42,
            status: 'ACCEPTED',
            donorName: 'Asha',
            bloodGroup: 'O_POSITIVE',
            distanceKm: 1.5,
            donorPhone: '9876543210',
          }}
          index={0}
          requestId={10}
        />
      </ToastProvider>
    );

    const confirmBtn = screen.getByTitle('Confirm donation');
    expect(confirmBtn.disabled).toBe(false);
    const t0 = performance.now();
    fireEvent.click(confirmBtn);
    const triggerDelayMs = triggeredAt - t0;
    expect(triggeredAt).toBeGreaterThan(0);
    expect(triggerDelayMs).toBeLessThan(16);
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringContaining('/requests/10/responses/42/confirm'),
      expect.any(Object)
    );

    const loginQc = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });
    render(
      <QueryClientProvider client={loginQc}>
        <MemoryRouter>
          <AuthProvider>
            <ToastProvider>
              <Login />
            </ToastProvider>
          </AuthProvider>
        </MemoryRouter>
      </QueryClientProvider>
    );
    const signInBtn = screen.getByRole('button', { name: /Sign In/i });
    expect(signInBtn.disabled).toBe(false);
  });
});
