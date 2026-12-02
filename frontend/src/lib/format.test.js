import { describe, it, expect } from 'vitest';
import { formatDate, formatDateTime, formatRelative, labelFor } from './format';

describe('formatDate', () => {
  it('formats an ISO string with timezone', () => {
    const result = formatDate('2026-11-03T14:30:00+05:30');
    expect(result).toMatch(/3.*Nov.*2026/);
  });

  it('formats an ISO string without timezone (assumes IST)', () => {
    const result = formatDate('2026-11-03T14:30:00');
    expect(result).toMatch(/3.*Nov.*2026/);
  });

  it('formats a Java LocalDate array [yyyy, mm, dd]', () => {
    const result = formatDate([2026, 11, 3]);
    expect(result).toMatch(/3.*Nov.*2026/);
  });

  it('formats an epoch number', () => {
    const ts = new Date('2026-11-03T10:00:00Z').getTime();
    const result = formatDate(ts);
    expect(result).toMatch(/Nov.*2026/);
  });

  it('returns "Not available" for null', () => {
    expect(formatDate(null)).toBe('Not available');
  });

  it('returns "Not available" for undefined', () => {
    expect(formatDate(undefined)).toBe('Not available');
  });

  it('returns "Not available" for empty string', () => {
    expect(formatDate('')).toBe('Not available');
  });

  it('returns "Not available" for invalid date string', () => {
    expect(formatDate('not-a-date')).toBe('Not available');
  });
});

describe('formatDateTime', () => {
  it('includes time in the output', () => {
    const result = formatDateTime('2026-11-03T14:30:00+05:30');
    expect(result).toMatch(/Nov/);
    // Should include some form of time
    expect(result).toMatch(/\d{1,2}:\d{2}/);
  });

  it('returns "Not available" for null', () => {
    expect(formatDateTime(null)).toBe('Not available');
  });
});

describe('formatRelative', () => {
  it('returns "just now" for current time', () => {
    const result = formatRelative(new Date().toISOString());
    expect(result).toBe('just now');
  });

  it('returns minutes ago for recent times', () => {
    const fiveMinAgo = new Date(Date.now() - 5 * 60_000).toISOString();
    const result = formatRelative(fiveMinAgo);
    expect(result).toBe('5 min ago');
  });

  it('returns hours ago', () => {
    const twoHoursAgo = new Date(Date.now() - 2 * 3600_000).toISOString();
    const result = formatRelative(twoHoursAgo);
    expect(result).toBe('2 hr ago');
  });

  it('returns empty string for null', () => {
    expect(formatRelative(null)).toBe('');
  });
});

describe('labelFor', () => {
  it('maps known enums', () => {
    expect(labelFor('WHOLE_BLOOD')).toBe('Whole blood');
    expect(labelFor('PARTIALLY_FILLED')).toBe('Partially filled');
    expect(labelFor('CRITICAL')).toBe('Critical');
    expect(labelFor('CONFIRMED_DONATED')).toBe('Donation confirmed');
    expect(labelFor('NO_SHOW')).toBe('No show');
  });

  it('title-cases unknown enums', () => {
    expect(labelFor('SOME_NEW_STATUS')).toBe('Some New Status');
  });

  it('returns empty string for null', () => {
    expect(labelFor(null)).toBe('');
  });

  it('returns empty string for undefined', () => {
    expect(labelFor(undefined)).toBe('');
  });

  it('returns empty string for empty string', () => {
    expect(labelFor('')).toBe('');
  });
});
