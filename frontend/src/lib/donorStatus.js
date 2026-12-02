/**
 * Derives the donor's current readiness label and colour token from the
 * profile object returned by GET /donors/me/profile.
 *
 * Used by AccountBlock (sidebar chip) and DonorDashboard.
 */
import { formatDate } from './format';

/**
 * @param {object|null} profile  — donor profile data (may be null while loading)
 * @returns {{ label: string, color: 'teal'|'gold'|'white/50' }}
 */
export function getDonorReadiness(profile) {
  if (!profile) {
    return { label: 'Loading…', color: 'white/50' };
  }
  if (!profile.fullName || !profile.bloodGroup) {
    return { label: 'Profile incomplete', color: 'white/50' };
  }
  if (profile.activeCommitment) {
    return { label: 'Committed to a donation', color: 'gold' };
  }
  if (!profile.available) {
    return { label: 'Alerts paused', color: 'white/50' };
  }
  if (!profile.eligibleNow && profile.nextEligibleDate) {
    const dateStr = formatDate(profile.nextEligibleDate);
    return { label: `Next donation ${dateStr}`, color: 'gold' };
  }
  if (profile.eligibleNow) {
    return { label: 'Eligible', color: 'teal' };
  }
  return { label: 'Alerts paused', color: 'white/50' };
}
