import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor, act } from '../../test/test-utils';
import React from 'react';
import fs from 'fs';
import path from 'path';

// Mock react-router-dom
const mockNavigate = vi.fn();
vi.mock('react-router-dom', () => ({
  useNavigate: () => mockNavigate,
  useLocation: () => ({ pathname: '/test' }),
  MemoryRouter: ({ children }) => children,
}));

// Mock api
const mockSend = vi.fn();
const mockFeedback = vi.fn();
const mockGetProfile = vi.fn();
vi.mock('../../lib/api', () => ({
  chat: {
    send: (...args) => mockSend(...args),
    feedback: (...args) => mockFeedback(...args),
    getFaq: vi.fn(),
  },
  donor: {
    getProfile: (...args) => mockGetProfile(...args),
  },
}));

// Mutable mock user so all 3 roles + logout can be tested
let mockUser = { userId: 1, id: 1, email: 'test@test.com', role: 'DONOR', name: 'Test User' };
vi.mock('../../context/AuthContext', () => ({
  useAuth: () => ({ user: mockUser, logout: vi.fn() }),
  AuthProvider: ({ children }) => children,
}));

// Mock framer-motion
const stripMotion = ({
  whileHover: _wh,
  whileTap: _wt,
  initial: _i,
  animate: _a,
  exit: _e,
  transition: _t,
  layoutId: _l,
  ...rest
}) => rest;

vi.mock('framer-motion', () => ({
  motion: {
    button: React.forwardRef(({ children, ...props }, ref) =>
      React.createElement('button', { ...stripMotion(props), ref }, children)
    ),
    div: React.forwardRef(({ children, ...props }, ref) =>
      React.createElement('div', { ...stripMotion(props), ref }, children)
    ),
    span: React.forwardRef(({ children, ...props }, ref) =>
      React.createElement('span', { ...stripMotion(props), ref }, children)
    ),
  },
  AnimatePresence: ({ children }) => children,
  MotionConfig: ({ children }) => children,
  useReducedMotion: () => false,
}));

const { JaanuWidget } = await import('./JaanuWidget');

function renderWidget() {
  return render(React.createElement(JaanuWidget));
}

describe('JaanuWidget', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    sessionStorage.clear();
    mockUser = { userId: 1, id: 1, email: 'test@test.com', role: 'DONOR', name: 'Test User' };
    mockSend.mockReset();
    mockFeedback.mockReset();
    mockGetProfile.mockReset();
  });

  it('renders launcher button with J monogram', () => {
    renderWidget();
    expect(screen.getByText('J')).toBeTruthy();
  });

  it('opens panel on launcher click and shows calm Jaanu tagline', async () => {
    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => {
      expect(screen.getByText('Jaanu')).toBeTruthy();
    });
    expect(screen.queryByText(/Any doubts/)).toBeTruthy();
  });

  it('shows donor quick questions when opened', async () => {
    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => {
      expect(screen.getByText('When can I donate next?')).toBeTruthy();
    });
    expect(screen.getByText('Am I eligible to donate?')).toBeTruthy();
    expect(screen.getByText('Why am I not getting alerts?')).toBeTruthy();
  });

  it('shows exact welcome messages for DONOR, REQUESTER, and ADMIN with calm tone and zero exclamation marks', async () => {
    // DONOR
    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => {
      expect(screen.queryByText(/Hello Test, I am Jaanu, the GoldenHour assistant\./)).toBeTruthy();
    });

    // REQUESTER
    mockUser = { userId: 2, email: 'hospital@test.com', role: 'REQUESTER' };
    const { unmount: unmountHosp } = renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => {
      expect(screen.queryByText('Hello, I am Jaanu. Ask me about verification, posting requests or how donors are matched.')).toBeTruthy();
      expect(screen.getByText('Is my hospital approved?')).toBeTruthy();
    });
    unmountHosp();

    // ADMIN
    mockUser = { userId: 3, email: 'admin@test.com', role: 'ADMIN' };
    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => {
      expect(screen.queryByText('Hello, I am Jaanu. Ask me about hospital verification, the email queue or system settings.')).toBeTruthy();
      expect(screen.getByText('How many hospitals are pending?')).toBeTruthy();
    });
  });

  it('contains zero exclamation marks or "Ask away" in Jaanu UI source copy', () => {
    const widgetSrc = fs.readFileSync(path.resolve(__dirname, 'JaanuWidget.jsx'), 'utf8');
    // Remove JS logical-negation operators (!open, !text, !==, !=, !==) before checking copy
    const stringLiterals = widgetSrc.match(/(['"`])(?:\\.|(?!\1).)*\1/g) || [];
    for (const lit of stringLiterals) {
      expect(lit).not.toMatch(/Ask away/i);
      expect(lit).not.toMatch(/!/);
    }
  });

  it('does not show Telugu language toggle', async () => {
    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => {
      expect(screen.getByText('Jaanu')).toBeTruthy();
    });
    const allButtons = document.querySelectorAll('button');
    const enToggle = Array.from(allButtons).find((b) => b.textContent.trim() === 'EN');
    expect(enToggle).toBeFalsy();
  });

  it('fetches donor first name from donor.getProfile when AuthContext user has no name', async () => {
    mockUser = { userId: 5, email: 'donor@gmail.com', role: 'DONOR' };
    mockGetProfile.mockResolvedValue({ fullName: 'Asha Kumari' });
    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => {
      expect(screen.queryByText(/Hello Asha, I am Jaanu/)).toBeTruthy();
    });
  });

  it('sends message and displays reply with action chips', async () => {
    mockSend.mockResolvedValue({
      id: 'abc123',
      reply: 'You can donate now.',
      source: 'personal',
      suggestions: [],
      actions: [{ label: 'Go to Profile', route: '/donor/profile' }],
    });

    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => expect(screen.getByText('Jaanu')).toBeTruthy());

    const textarea = document.querySelector('textarea');
    fireEvent.change(textarea, { target: { value: 'When can I donate next?' } });
    await act(async () => {
      fireEvent.click(document.querySelector('button[type="submit"]'));
    });

    await waitFor(() => {
      expect(screen.getByText('You can donate now.')).toBeTruthy();
    });
    expect(screen.getByText('Go to Profile')).toBeTruthy();
  });

  it('clicking a quick-question chip sends it immediately', async () => {
    mockSend.mockResolvedValue({
      id: 'q1',
      reply: 'You appear eligible.',
      source: 'personal',
      suggestions: [],
      actions: [],
    });

    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => expect(screen.getByText('When can I donate next?')).toBeTruthy());

    await act(async () => {
      fireEvent.click(screen.getByText('When can I donate next?'));
    });

    await waitFor(() => {
      expect(mockSend).toHaveBeenCalledWith('When can I donate next?');
    });
  });

  it('handles 404 and 5xx errors with Retry once, preserves typed input, and logs status/body without tokens', async () => {
    const consoleSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
    const error = new Error('Not found');
    error.status = 404;
    error.body = { status: 404, code: 'NOT_FOUND', message: 'The requested resource was not found' };
    mockSend.mockRejectedValue(error);

    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => expect(document.querySelector('textarea')).toBeTruthy());

    const textarea = document.querySelector('textarea');
    fireEvent.change(textarea, { target: { value: 'test question' } });
    await act(async () => {
      fireEvent.click(document.querySelector('button[type="submit"]'));
    });

    await waitFor(() => {
      expect(screen.queryByText('Jaanu is unavailable right now. Please try again in a moment.')).toBeTruthy();
    });

    expect(textarea.value).toBe('test question');
    expect(consoleSpy).toHaveBeenCalled();
    const logged = JSON.stringify(consoleSpy.mock.calls[0]);
    expect(logged).toContain('404');
    expect(logged).not.toContain('Bearer');

    // Retry resends once
    mockSend.mockResolvedValueOnce({ id: 'ok-retry', reply: 'Recovered reply.', source: 'faq', suggestions: [], actions: [] });
    const retryBtn = screen.getByText('Retry');
    await act(async () => {
      fireEvent.click(retryBtn);
    });
    await waitFor(() => {
      expect(screen.getByText('Recovered reply.')).toBeTruthy();
    });
    expect(mockSend).toHaveBeenCalledTimes(2);
    expect(screen.queryByText('Retry')).toBeNull();
    consoleSpy.mockRestore();
  });

  it('handles 429 rate limit and 401 session errors specifically without Retry', async () => {
    const consoleSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
    const rateErr = new Error('Rate limited');
    rateErr.status = 429;
    mockSend.mockRejectedValueOnce(rateErr);

    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => expect(document.querySelector('textarea')).toBeTruthy());

    fireEvent.change(document.querySelector('textarea'), { target: { value: 'test 429' } });
    await act(async () => {
      fireEvent.click(document.querySelector('button[type="submit"]'));
    });

    await waitFor(() => {
      expect(screen.queryByText('You are sending messages too quickly. Please wait a minute.')).toBeTruthy();
    });
    expect(screen.queryByText('Retry')).toBeNull();

    const authErr = new Error('Session ended');
    authErr.status = 401;
    mockSend.mockRejectedValueOnce(authErr);
    fireEvent.change(document.querySelector('textarea'), { target: { value: 'test 401' } });
    await act(async () => {
      fireEvent.click(document.querySelector('button[type="submit"]'));
    });

    await waitFor(() => {
      expect(screen.queryByText('Your session has ended. Please sign in again.')).toBeTruthy();
    });
    expect(screen.queryByText('Retry')).toBeNull();
    consoleSpy.mockRestore();
  });

  it('handles network error (status 0) with connection message', async () => {
    const consoleSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
    const error = new Error('Network failure');
    error.status = 0;
    mockSend.mockRejectedValue(error);

    renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => expect(document.querySelector('textarea')).toBeTruthy());

    fireEvent.change(document.querySelector('textarea'), { target: { value: 'test net' } });
    await act(async () => {
      fireEvent.click(document.querySelector('button[type="submit"]'));
    });

    await waitFor(() => {
      expect(screen.queryByText('Check your connection and try again.')).toBeTruthy();
    });
    consoleSpy.mockRestore();
  });

  it('clears chat history when user logs out', async () => {
    mockSend.mockResolvedValue({ id: 'm1', reply: 'First user reply.', source: 'faq', suggestions: [], actions: [] });

    const view = renderWidget();
    fireEvent.click(screen.getByText('J'));
    await waitFor(() => expect(document.querySelector('textarea')).toBeTruthy());

    fireEvent.change(document.querySelector('textarea'), { target: { value: 'What is GoldenHour?' } });
    await act(async () => {
      fireEvent.click(document.querySelector('button[type="submit"]'));
    });
    await waitFor(() => expect(screen.getByText('First user reply.')).toBeTruthy());
    expect(sessionStorage.getItem('jaanu_chat_history')).toBeTruthy();

    // Simulate logout -> user becomes null
    mockUser = null;
    view.rerender(React.createElement(JaanuWidget));

    await waitFor(() => {
      expect(sessionStorage.getItem('jaanu_chat_history')).toBeNull();
      expect(screen.queryByText('First user reply.')).toBeNull();
    });
  });
});
