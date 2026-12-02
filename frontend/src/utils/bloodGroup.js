/**
 * Blood Group Display Utilities
 * Standardizes blood group formatting across the application
 */

/**
 * Formats blood group enum to user-friendly display
 * @param {string} bloodGroup - Enum value (e.g., "O_NEGATIVE", "A_POSITIVE")
 * @returns {string} Display format (e.g., "O-", "A+")
 */
export const formatBloodGroup = (bloodGroup) => {
  if (!bloodGroup) return '';
  
  const mapping = {
    'A_POSITIVE': 'A+',
    'A_NEGATIVE': 'A-',
    'B_POSITIVE': 'B+',
    'B_NEGATIVE': 'B-',
    'AB_POSITIVE': 'AB+',
    'AB_NEGATIVE': 'AB-',
    'O_POSITIVE': 'O+',
    'O_NEGATIVE': 'O-'
  };
  
  return mapping[bloodGroup] || bloodGroup;
};

/**
 * All blood group options for dropdowns/selection
 */
export const BLOOD_GROUPS = [
  { value: 'A_POSITIVE', label: 'A+' },
  { value: 'A_NEGATIVE', label: 'A-' },
  { value: 'B_POSITIVE', label: 'B+' },
  { value: 'B_NEGATIVE', label: 'B-' },
  { value: 'AB_POSITIVE', label: 'AB+' },
  { value: 'AB_NEGATIVE', label: 'AB-' },
  { value: 'O_POSITIVE', label: 'O+' },
  { value: 'O_NEGATIVE', label: 'O-' }
];