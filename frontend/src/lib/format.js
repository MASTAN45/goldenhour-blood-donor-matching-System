/**
 * Shared formatting utilities — dates, times, enum labels.
 * No PII is ever sent off-device; these are pure client-side helpers.
 */

const IST_TZ = 'Asia/Kolkata';

/**
 * Parse a date value that may be:
 *   - an ISO string (with or without timezone offset)
 *   - a Java LocalDate array [yyyy, mm, dd]
 *   - a Unix epoch number (ms)
 * Returns a Date object or null.
 */
function parseDate(value) {
  if (!value) return null;
  try {
    if (Array.isArray(value)) {
      // Java serialized LocalDate: [year, month(1-based), day]
      const [y, m, d] = value;
      return new Date(y, m - 1, d);
    }
    if (typeof value === 'number') return new Date(value);
    if (typeof value === 'string') {
      // ISO string without timezone → assume IST (+05:30)
      const str = /T/.test(value) && !/[Zz]|[+-]\d{2}:?\d{2}$/.test(value)
        ? value + '+05:30'
        : value;
      return new Date(str);
    }
    return null;
  } catch {
    return null;
  }
}

/** Format a date as "12 Nov 2026" in IST. Returns "Not available" on bad input. */
export function formatDate(value) {
  const d = parseDate(value);
  if (!d || isNaN(d.getTime())) return 'Not available';
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: IST_TZ,
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(d);
}

/** Format a date+time as "12 Nov 2026, 14:30" in IST. */
export function formatDateTime(value) {
  const d = parseDate(value);
  if (!d || isNaN(d.getTime())) return 'Not available';
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: IST_TZ,
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(d);
}

/** Relative time — "2 hours ago", "just now", etc. */
export function formatRelative(value) {
  const d = parseDate(value);
  if (!d || isNaN(d.getTime())) return '';
  const diffMs = Date.now() - d.getTime();
  const diffMins = Math.floor(diffMs / 60_000);
  if (diffMins < 1) return 'just now';
  if (diffMins < 60) return `${diffMins} min ago`;
  const diffHrs = Math.floor(diffMins / 60);
  if (diffHrs < 24) return `${diffHrs} hr ago`;
  const diffDays = Math.floor(diffHrs / 24);
  if (diffDays === 1) return 'yesterday';
  if (diffDays < 30) return `${diffDays} days ago`;
  return formatDate(value);
}

// ---------------------------------------------------------------------------
// Enum → human label map
// ---------------------------------------------------------------------------
const ENUM_LABELS = {
  // Blood components
  WHOLE_BLOOD: 'Whole blood',
  PLATELETS: 'Platelets',
  PLASMA: 'Plasma',
  RBC: 'Red blood cells',
  CRYOPRECIPITATE: 'Cryoprecipitate',

  // Urgency
  CRITICAL: 'Critical',
  URGENT: 'Urgent',
  ROUTINE: 'Routine',

  // Request status
  OPEN: 'Open',
  PARTIALLY_FILLED: 'Partially filled',
  FILLED: 'Filled',
  FULFILLED: 'Fulfilled',
  EXPIRED: 'Expired',
  CANCELLED: 'Cancelled',

  // Response status
  ACCEPTED: 'Accepted',
  WITHDRAWN: 'Withdrawn',
  NO_SHOW: 'No show',
  CONFIRMED_DONATED: 'Donation confirmed',
  DECLINED: 'Declined',

  // Hospital type
  GOVERNMENT: 'Government',
  PRIVATE: 'Private',
  TRUST: 'Trust',
  BLOOD_BANK: 'Blood bank',
  OTHER: 'Other',

  // Gender
  MALE: 'Male',
  FEMALE: 'Female',

  // Verification
  VERIFIED: 'Verified',
  PENDING: 'Pending',
  REJECTED: 'Rejected',
};

/**
 * Map a raw backend enum string to a readable label.
 * Falls back to title-casing the value with underscores replaced by spaces.
 */
export function labelFor(value) {
  if (!value) return '';
  if (ENUM_LABELS[value]) return ENUM_LABELS[value];
  return String(value)
    .toLowerCase()
    .replace(/_/g, ' ')
    .replace(/\b\w/g, (c) => c.toUpperCase());
}
