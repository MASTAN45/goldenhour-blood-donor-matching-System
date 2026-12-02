// LifeLink Design System - Static Style Maps
// Dark-only theme. Never use dynamic Tailwind class interpolation. Always reference these maps.

// ─── Urgency Styles ─────────────────────────────────
// Backend enum: CRITICAL, URGENT, ROUTINE (not PLANNED)
export const URGENCY_STYLES = {
  CRITICAL: {
    text: 'text-crimson',
    bg: 'bg-crimson/20',
    border: 'border-crimson/30',
    gradient: 'bg-gradient-to-br from-crimson to-magenta',
    gradientSubtle: 'bg-gradient-to-br from-crimson/20 to-magenta/20',
    glow: 'glow-crimson',
    ring: 'ring-crimson',
    badge: 'bg-crimson/20 text-crimson border-crimson/30',
    dot: 'bg-crimson',
    hex: '#FF2D55',
    pulse: true,
    label: 'Critical',
    expiryHint: '6 hours',
  },
  URGENT: {
    text: 'text-gold',
    bg: 'bg-gold/20',
    border: 'border-gold/30',
    gradient: 'bg-gradient-to-br from-gold to-amber-600',
    gradientSubtle: 'bg-gradient-to-br from-gold/20 to-amber-600/20',
    glow: 'glow-gold',
    ring: 'ring-gold',
    badge: 'bg-gold/20 text-gold border-gold/30',
    dot: 'bg-gold',
    hex: '#FFB020',
    pulse: false,
    label: 'Urgent',
    expiryHint: '24 hours',
  },
  ROUTINE: {
    text: 'text-teal',
    bg: 'bg-teal/20',
    border: 'border-teal/30',
    gradient: 'bg-gradient-to-br from-teal to-emerald-500',
    gradientSubtle: 'bg-gradient-to-br from-teal/20 to-emerald-500/20',
    glow: 'glow-teal',
    ring: 'ring-teal',
    badge: 'bg-teal/20 text-teal border-teal/30',
    dot: 'bg-teal',
    hex: '#14B8A6',
    pulse: false,
    label: 'Routine',
    expiryHint: '7 days',
  },
};

// Fallback for unknown urgency
export const getUrgencyStyle = (urgency) =>
  URGENCY_STYLES[urgency] || URGENCY_STYLES.ROUTINE;

// ─── Blood Group Styles ─────────────────────────────
// Backend enum: A_POSITIVE, A_NEGATIVE, B_POSITIVE, B_NEGATIVE,
//               AB_POSITIVE, AB_NEGATIVE, O_POSITIVE, O_NEGATIVE
export const BLOOD_STYLES = {
  A_POSITIVE:  { label: 'A+',  color: 'text-blood-a_pos',  bg: 'bg-blood-a_pos/20',  fill: '#E63946', border: 'border-blood-a_pos/30' },
  A_NEGATIVE:  { label: 'A−',  color: 'text-blood-a_neg',  bg: 'bg-blood-a_neg/20',  fill: '#D62828', border: 'border-blood-a_neg/30' },
  B_POSITIVE:  { label: 'B+',  color: 'text-blood-b_pos',  bg: 'bg-blood-b_pos/20',  fill: '#F77F00', border: 'border-blood-b_pos/30' },
  B_NEGATIVE:  { label: 'B−',  color: 'text-blood-b_neg',  bg: 'bg-blood-b_neg/20',  fill: '#FCBF49', border: 'border-blood-b_neg/30' },
  AB_POSITIVE: { label: 'AB+', color: 'text-blood-ab_pos', bg: 'bg-blood-ab_pos/20', fill: '#06D6A0', border: 'border-blood-ab_pos/30' },
  AB_NEGATIVE: { label: 'AB−', color: 'text-blood-ab_neg', bg: 'bg-blood-ab_neg/20', fill: '#118AB2', border: 'border-blood-ab_neg/30' },
  O_POSITIVE:  { label: 'O+',  color: 'text-blood-o_pos',  bg: 'bg-blood-o_pos/20',  fill: '#8338EC', border: 'border-blood-o_pos/30' },
  O_NEGATIVE:  { label: 'O−',  color: 'text-blood-o_neg',  bg: 'bg-blood-o_neg/20',  fill: '#3A0CA3', border: 'border-blood-o_neg/30' },
};

export const getBloodStyle = (group) =>
  BLOOD_STYLES[group] || { label: group, color: 'text-white', bg: 'bg-white/10', fill: '#888', border: 'border-white/10' };

// ─── Donor Response Status Styles ────────────────────
export const RESPONSE_STATUS_STYLES = {
  ACCEPTED:          { label: 'Accepted',   text: 'text-teal',    bg: 'bg-teal/20',    border: 'border-teal/30',    dot: 'bg-teal' },
  DECLINED:          { label: 'Declined',   text: 'text-white/40', bg: 'bg-gray-500/20', border: 'border-gray-500/30', dot: 'bg-gray-500' },
  NOTIFIED:          { label: 'Notified',   text: 'text-gold',    bg: 'bg-gold/20',    border: 'border-gold/30',    dot: 'bg-gold' },
  AUTO_CLOSED:       { label: 'Auto Closed',text: 'text-white/40', bg: 'bg-gray-500/20', border: 'border-gray-500/30', dot: 'bg-gray-500' },
  CONFIRMED_DONATED: { label: 'Donated',    text: 'text-teal',    bg: 'bg-teal/20',    border: 'border-teal/30',    dot: 'bg-teal' },
  NO_SHOW:           { label: 'No Show',    text: 'text-crimson',  bg: 'bg-crimson/20', border: 'border-crimson/30', dot: 'bg-crimson' },
  TIMEOUT:           { label: 'Timeout',    text: 'text-white/40', bg: 'bg-gray-500/20', border: 'border-gray-500/30', dot: 'bg-gray-500' },
  EXPIRED:           { label: 'Expired',    text: 'text-white/40', bg: 'bg-gray-500/20', border: 'border-gray-500/30', dot: 'bg-gray-500' },
};

export const getResponseStatusStyle = (status) =>
  RESPONSE_STATUS_STYLES[status] || RESPONSE_STATUS_STYLES.NOTIFIED;

// ─── Request Status Styles ───────────────────────────
export const REQUEST_STATUS_STYLES = {
  OPEN:             { label: 'Open',             text: 'text-gold',    bg: 'bg-gold/20',    border: 'border-gold/30' },
  PARTIALLY_FILLED: { label: 'Partially Filled', text: 'text-gold',    bg: 'bg-gold/20',    border: 'border-gold/30' },
  FILLED:           { label: 'Filled',           text: 'text-teal',    bg: 'bg-teal/20',    border: 'border-teal/30' },
  FULFILLED:        { label: 'Fulfilled',        text: 'text-teal',    bg: 'bg-teal/20',    border: 'border-teal/30' },
  EXPIRED:          { label: 'Expired',          text: 'text-white/50', bg: 'bg-gray-500/20', border: 'border-gray-500/30' },
  CANCELLED:        { label: 'Cancelled',        text: 'text-crimson', bg: 'bg-crimson/20', border: 'border-crimson/30' },
};

export const getRequestStatusStyle = (status) =>
  REQUEST_STATUS_STYLES[status] || REQUEST_STATUS_STYLES.OPEN;

// ─── Stat Card Colors (static) ──────────────────────
export const STAT_COLORS = {
  crimson: { bg: 'bg-crimson/20', text: 'text-crimson', glow: 'glow-crimson' },
  teal:    { bg: 'bg-teal/20',    text: 'text-teal',    glow: 'glow-teal' },
  gold:    { bg: 'bg-gold/20',    text: 'text-gold',    glow: 'glow-gold' },
  magenta: { bg: 'bg-magenta/20', text: 'text-magenta', glow: '' },
};

export const getStatColor = (color) =>
  STAT_COLORS[color] || STAT_COLORS.teal;
