export const bloodGroupDisplay = (bg) => {
  const map = {
    A_POSITIVE: 'A+', A_NEGATIVE: 'A-',
    B_POSITIVE: 'B+', B_NEGATIVE: 'B-',
    AB_POSITIVE: 'AB+', AB_NEGATIVE: 'AB-',
    O_POSITIVE: 'O+', O_NEGATIVE: 'O-'
  };
  return map[bg] || bg;
};

export const bloodGroupColor = (bg) => {
  const colors = {
    A_POSITIVE: 'blood-a_pos', A_NEGATIVE: 'blood-a_neg',
    B_POSITIVE: 'blood-b_pos', B_NEGATIVE: 'blood-b_neg',
    AB_POSITIVE: 'blood-ab_pos', AB_NEGATIVE: 'blood-ab_neg',
    O_POSITIVE: 'blood-o_pos', O_NEGATIVE: 'blood-o_neg'
  };
  return colors[bg] || 'crimson';
};

export const urgencyColor = (urgency) => {
  const colors = { CRITICAL: 'crimson', URGENT: 'gold', ROUTINE: 'teal' };
  return colors[urgency] || 'gray-500';
};

export const formatDistance = (km) => {
  if (km < 1) return `${Math.round(km * 1000)}m`;
  return `${km.toFixed(1)} km`;
};

export const parseISTTime = (isoStr) => {
  if (!isoStr) return null;
  const clean = isoStr.split('.')[0];
  return new Date(clean + '+05:30');
};

export const formatISTTime = (date) => {
  if (!date) return '';
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date instanceof Date ? date : new Date(date));
};

export const timeUntil = (dateStr) => {
  const target = parseISTTime(dateStr);
  if (!target) return '';
  const diff = target - new Date();
  if (diff <= 0) return 'Expired';
  const hours = Math.floor(diff / 3600000);
  const mins = Math.floor((diff % 3600000) / 60000);
  if (hours > 24) return `${Math.floor(hours / 24)}d ${hours % 24}h`;
  if (hours > 0) return `${hours}h ${mins}m`;
  return `${mins}m`;
};

export const cn = (...classes) => classes.filter(Boolean).join(' ');

export const ONGOLE_CENTER = { lat: 15.5057, lng: 80.0499 };

export const DEMO_LOCATIONS = [
  { name: 'Ongole Center', lat: 15.5057, lng: 80.0499 },
  { name: 'Kurnool Road', lat: 15.5050, lng: 80.0330 },
  { name: 'Trunk Road', lat: 15.5030, lng: 80.0520 },
  { name: 'Santhapeta', lat: 15.5120, lng: 80.0450 },
  { name: 'Guntur', lat: 16.3067, lng: 80.4365 },
  { name: 'Vijayawada', lat: 16.5062, lng: 80.6480 },
  { name: 'Hyderabad', lat: 17.3850, lng: 78.4867 }
];

export const isInIndia = (lat, lon) => {
  return lat >= 5 && lat <= 40 && lon >= 65 && lon <= 100;
};
