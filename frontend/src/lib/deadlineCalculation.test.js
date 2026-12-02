import { describe, it, expect, beforeEach, vi } from 'vitest';
import { REACH_WINDOWS } from '../config/reachWindows';

describe('Deadline Calculation', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  const calculateDeadline = (requestId, expiresAt, urgency, acceptTime) => {
    if (acceptTime) {
      localStorage.setItem(`accept_${requestId}`, acceptTime.toString());
    }
    
    const acceptTimeStr = localStorage.getItem(`accept_${requestId}`);
    if (!acceptTimeStr) return null;
    
    const acceptTimeMs = parseInt(acceptTimeStr);
    const windowMinutes = REACH_WINDOWS[urgency];
    if (!windowMinutes) return { deadline: new Date(expiresAt), hasWindow: false };
    
    const windowDeadline = new Date(acceptTimeMs + windowMinutes * 60 * 1000);
    const expiresDate = new Date(expiresAt);
    const deadline = windowDeadline < expiresDate ? windowDeadline : expiresDate;
    return { deadline, hasWindow: true };
  };

  it('CRITICAL has 60 minute window', () => {
    const acceptTime = Date.now();
    const expiresAt = new Date(acceptTime + 6 * 60 * 60 * 1000).toISOString();
    const result = calculateDeadline(1, expiresAt, 'CRITICAL', acceptTime);
    
    expect(result.hasWindow).toBe(true);
    expect(result.deadline.getTime()).toBe(acceptTime + 60 * 60 * 1000);
  });

  it('URGENT has 180 minute window', () => {
    const acceptTime = Date.now();
    const expiresAt = new Date(acceptTime + 24 * 60 * 60 * 1000).toISOString();
    const result = calculateDeadline(2, expiresAt, 'URGENT', acceptTime);
    
    expect(result.hasWindow).toBe(true);
    expect(result.deadline.getTime()).toBe(acceptTime + 180 * 60 * 1000);
  });

  it('ROUTINE has no window, uses expiresAt', () => {
    const acceptTime = Date.now();
    const expiresAt = new Date(acceptTime + 7 * 24 * 60 * 60 * 1000).toISOString();
    const result = calculateDeadline(3, expiresAt, 'ROUTINE', acceptTime);
    
    expect(result.hasWindow).toBe(false);
    expect(result.deadline.getTime()).toBe(new Date(expiresAt).getTime());
  });

  it('deadline never exceeds expiresAt', () => {
    const acceptTime = Date.now();
    const expiresAt = new Date(acceptTime + 30 * 60 * 1000).toISOString();
    const result = calculateDeadline(4, expiresAt, 'CRITICAL', acceptTime);
    
    expect(result.deadline.getTime()).toBe(new Date(expiresAt).getTime());
  });

  it('returns null when no stored accept time', () => {
    const expiresAt = new Date(Date.now() + 60 * 60 * 1000).toISOString();
    const result = calculateDeadline(5, expiresAt, 'CRITICAL');
    
    expect(result).toBeNull();
  });

  it('persists accept time in localStorage', () => {
    const acceptTime = Date.now();
    localStorage.setItem('accept_99', acceptTime.toString());
    
    const stored = localStorage.getItem('accept_99');
    expect(stored).toBe(acceptTime.toString());
    expect(parseInt(stored)).toBe(acceptTime);
  });
});