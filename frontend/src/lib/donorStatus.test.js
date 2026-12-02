import { describe, it, expect } from 'vitest';
import { getDonorReadiness } from './donorStatus';

describe('getDonorReadiness', () => {
  it('returns Loading for null profile', () => {
    const r = getDonorReadiness(null);
    expect(r.label).toMatch(/Loading/);
    expect(r.color).toBe('white/50');
  });

  it('returns Profile incomplete when fullName is missing', () => {
    const r = getDonorReadiness({ bloodGroup: 'A_POSITIVE' });
    expect(r.label).toBe('Profile incomplete');
    expect(r.color).toBe('white/50');
  });

  it('returns Profile incomplete when bloodGroup is missing', () => {
    const r = getDonorReadiness({ fullName: 'Test User' });
    expect(r.label).toBe('Profile incomplete');
    expect(r.color).toBe('white/50');
  });

  it('returns Committed when activeCommitment exists', () => {
    const r = getDonorReadiness({
      fullName: 'Test User',
      bloodGroup: 'A_POSITIVE',
      available: true,
      eligibleNow: true,
      activeCommitment: { requestId: 1 },
    });
    expect(r.label).toBe('Committed to a donation');
    expect(r.color).toBe('gold');
  });

  it('returns Alerts paused when not available', () => {
    const r = getDonorReadiness({
      fullName: 'Test User',
      bloodGroup: 'A_POSITIVE',
      available: false,
      eligibleNow: true,
    });
    expect(r.label).toBe('Alerts paused');
    expect(r.color).toBe('white/50');
  });

  it('returns next donation date when not eligible but has nextEligibleDate', () => {
    const r = getDonorReadiness({
      fullName: 'Test User',
      bloodGroup: 'A_POSITIVE',
      available: true,
      eligibleNow: false,
      nextEligibleDate: '2026-12-25',
    });
    expect(r.label).toMatch(/Next donation/);
    expect(r.label).toMatch(/Dec/);
    expect(r.color).toBe('gold');
  });

  it('returns Eligible when eligibleNow is true', () => {
    const r = getDonorReadiness({
      fullName: 'Test User',
      bloodGroup: 'O_NEGATIVE',
      available: true,
      eligibleNow: true,
    });
    expect(r.label).toBe('Eligible');
    expect(r.color).toBe('teal');
  });

  it('returns Alerts paused as fallback when available but not eligible and no nextEligibleDate', () => {
    const r = getDonorReadiness({
      fullName: 'Test User',
      bloodGroup: 'B_POSITIVE',
      available: true,
      eligibleNow: false,
    });
    expect(r.label).toBe('Alerts paused');
    expect(r.color).toBe('white/50');
  });
});
