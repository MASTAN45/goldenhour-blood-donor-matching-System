import { describe, it, expect, vi, beforeEach } from 'vitest';
import React, { act } from 'react';
import { createRoot } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { AccountBlock } from './AccountBlock';
import { AppearanceControl } from './AppearanceControl';

// Mock AuthContext
let mockUser = {
  email: 'donor_test@example.com',
  role: 'DONOR',
  userId: 1,
};
const mockLogout = vi.fn();

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    user: mockUser,
    logout: mockLogout,
  }),
}));

// Mock api
vi.mock('../lib/api', () => ({
  donor: {
    getProfile: vi.fn().mockResolvedValue({
      fullName: 'Rahul Sharma',
      bloodGroup: 'O_POSITIVE',
      eligibleNow: true,
    }),
  },
  hospitals: {
    getMe: vi.fn().mockResolvedValue({
      name: 'City Care Hospital',
      status: 'VERIFIED',
    }),
  },
}));

describe('AccountBlock & AppearanceControl', () => {
  let container;
  let root;

  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  it('renders AppearanceControl with 2 options (dark-only, no light) and changes theme', async () => {
    await act(async () => {
      root.render(<AppearanceControl />);
    });

    const buttons = container.querySelectorAll('button[role="radio"]');
    expect(buttons.length).toBe(2);

    const darkBtn = Array.from(buttons).find(b => b.textContent.includes('Dark'));
    const systemBtn = Array.from(buttons).find(b => b.textContent.includes('System'));
    const lightBtn = Array.from(buttons).find(b => b.textContent.includes('Light'));

    expect(darkBtn).toBeDefined();
    expect(systemBtn).toBeDefined();
    expect(lightBtn).toBeUndefined();

    await act(async () => {
      systemBtn.click();
    });

    expect(localStorage.getItem('themePreference')).toBe('system');
    // System resolves to dark (no light theme exists)
    expect(document.body.className).toBe('');

    await act(async () => {
      darkBtn.click();
    });

    expect(localStorage.getItem('themePreference')).toBe('dark');
    expect(document.body.className).toBe('');
  });

  it('migrates stored light preference to dark on load', async () => {
    localStorage.setItem('themePreference', 'light');
    localStorage.setItem('theme', 'light');

    await act(async () => {
      root.render(<AppearanceControl />);
    });

    expect(localStorage.getItem('themePreference')).toBe('dark');
    expect(localStorage.getItem('theme')).toBe('dark');
    expect(document.body.className).toBe('');
  });

  it('never displays email prefix as fallback display name', async () => {
    mockUser = {
      email: 'john.doe@hospital.org',
      role: 'REQUESTER',
      userId: 2,
    };

    await act(async () => {
      root.render(
        <MemoryRouter>
          <AccountBlock />
        </MemoryRouter>
      );
    });

    // Content should NOT contain 'john.doe'
    expect(container.textContent).not.toContain('john.doe');
  });

  it('opens popup menu on click and closes on Escape key', async () => {
    mockUser = {
      email: 'donor@example.com',
      role: 'DONOR',
      userId: 3,
    };

    await act(async () => {
      root.render(
        <MemoryRouter>
          <AccountBlock />
        </MemoryRouter>
      );
    });

    const triggerBtn = container.querySelector('button[aria-haspopup="menu"]');
    expect(triggerBtn).not.toBeNull();
    expect(triggerBtn.getAttribute('aria-expanded')).toBe('false');

    // Click to open
    await act(async () => {
      triggerBtn.click();
    });

    expect(triggerBtn.getAttribute('aria-expanded')).toBe('true');
    const menu = container.querySelector('[role="menu"]');
    expect(menu).not.toBeNull();

    // Escape to close
    await act(async () => {
      triggerBtn.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    });

    expect(triggerBtn.getAttribute('aria-expanded')).toBe('false');
  });
});
