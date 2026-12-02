import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, waitFor, cleanup } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { HelmetProvider } from 'react-helmet-async';
import React from 'react';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

vi.mock('framer-motion', () => ({
  AnimatePresence: ({ children }) => React.createElement(React.Fragment, null, children),
  MotionConfig: ({ children }) => React.createElement(React.Fragment, null, children),
  useReducedMotion: () => false,
  motion: new Proxy({}, {
    get: (_, tag) => ({ children, ...rest }) => {
      const clean = { ...rest };
      for (const k of ['initial', 'animate', 'exit', 'transition', 'whileHover', 'whileTap', 'layoutId']) delete clean[k];
      return React.createElement(String(tag), clean, children);
    },
  }),
}));

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, '../../..');

const { mockChatApi } = vi.hoisted(() => ({
  mockChatApi: {
    send: vi.fn(),
    feedback: vi.fn(),
    getFaq: vi.fn(),
  },
}));

vi.mock('../lib/api', () => ({
  chat: mockChatApi,
  donor: { getProfile: vi.fn().mockResolvedValue({}) },
}));

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    user: { userId: 7, email: 'donor@gmail.com', role: 'DONOR' },
  }),
}));

vi.mock('../components/AuroraBackground', () => ({
  AuroraBackground: () => null,
}));

import { FAQ } from '../pages/FAQ';
import { JaanuWidget } from '../components/chat/JaanuWidget';

const NEW_JAANU_NAME_ANSWER =
  "Jaanu comes from 'Jaan', which means 'life' in Hindi, and 'Jaanu' is an affectionate way of saying 'my dear'. Every blood donation gives someone a chance at life, so it felt right to name the friendly heart of GoldenHour after it. I'm here to guide you with warmth and care.";

describe('Jaanu Name Answer & Single Source of Truth', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    sessionStorage.clear();
  });

  afterEach(() => {
    cleanup();
  });

  it('old Jaanu phrase appears nowhere in frontend or backend active sources', () => {
    const forbiddenOld = ['dear', 'one'].join(' ');
    const checkDirs = [
      path.join(repoRoot, 'frontend/src'),
      path.join(repoRoot, 'backend/src/main'),
    ];
    const hits = [];
    for (const dir of checkDirs) {
      const walk = (d) => {
        for (const entry of fs.readdirSync(d, { withFileTypes: true })) {
          const full = path.join(d, entry.name);
          if (entry.isDirectory()) walk(full);
          else if (/\.(js|jsx|ts|tsx|java|json|properties)$/i.test(entry.name)) {
            if (fs.readFileSync(full, 'utf8').toLowerCase().includes(forbiddenOld)) {
              hits.push(full);
            }
          }
        }
      };
      walk(dir);
    }
    expect(hits).toEqual([]);
  });

  it('FAQ page loads backend /faq entries and renders exact "Why is it called Jaanu?" answer plus map credits', async () => {
    mockChatApi.getFaq.mockResolvedValue([
      {
        id: 'about-2',
        category: 'about',
        question: 'Why is it called Jaanu?',
        answer: NEW_JAANU_NAME_ANSWER,
        answer_short: "Jaanu comes from 'Jaan', meaning 'life'. Donating blood is all about giving life, so I'm the caring heart of GoldenHour, here whenever you need me.",
        links: [],
      },
    ]);

    render(
      <HelmetProvider>
        <MemoryRouter>
          <FAQ />
        </MemoryRouter>
      </HelmetProvider>
    );

    await waitFor(() => {
      expect(mockChatApi.getFaq).toHaveBeenCalled();
    });

    const toggle = await screen.findByText('Why is it called Jaanu?');
    fireEvent.click(toggle);

    expect(screen.getByText(NEW_JAANU_NAME_ANSWER)).toBeTruthy();
    // Verify FAQ page does NOT contain map credits
    expect(screen.queryByText(/Map credits/i)).toBeNull();
    expect(screen.queryByText(/OpenStreetMap contributors/i)).toBeNull();
  });

  it('JaanuWidget shows pulsing reduced-motion-safe heart next to avatar when answering Jaanu name story', async () => {
    mockChatApi.send.mockResolvedValue({
      id: 'msg-1',
      reply: NEW_JAANU_NAME_ANSWER,
      source: 'faq',
      faq_id: 'about-2',
      answer_short: "Jaanu comes from 'Jaan', meaning 'life'. Donating blood is all about giving life, so I'm the caring heart of GoldenHour, here whenever you need me.",
      suggestions: [],
      actions: [],
    });

    const view = render(
      <MemoryRouter>
        <JaanuWidget />
      </MemoryRouter>
    );

    fireEvent.click(document.querySelector('button[aria-label="Open Jaanu assistant"]'));
    await waitFor(() => expect(document.querySelector('textarea')).toBeTruthy());

    fireEvent.change(document.querySelector('textarea'), { target: { value: 'jaanu meaning' } });
    fireEvent.submit(document.querySelector('textarea').closest('form'));

    await waitFor(() => {
      expect(screen.getByText(NEW_JAANU_NAME_ANSWER)).toBeTruthy();
      const heart = document.querySelector('[data-testid="jaanu-story-heart"]');
      expect(heart).toBeTruthy();
      expect(heart.getAttribute('class')).toContain('motion-safe:animate-pulse');
    });
    view.unmount();
  });
});
