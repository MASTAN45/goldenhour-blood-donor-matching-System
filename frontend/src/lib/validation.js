const COMMON_PASSWORDS = new Set([
  'password', 'password1', 'password@123', 'password@1234', 'admin@123',
  'qwerty123', 'welcome123', 'welcome@123', 'letmein123', 'iloveyou1',
  '12345678', '123456789', 'abcd1234', 'abc@1234'
]);

export const validateDonorEmail = (email, allowedDomains = 'gmail.com') => {
  if (!email) return 'Email is required';
  const trimmed = email.trim().toLowerCase();
  const domains = allowedDomains.split(',').map(d => d.trim());
  const domainPattern = domains.map(d => d.replace('.', '\\.')).join('|');
  const regex = new RegExp(`^[a-z0-9][a-z0-9.]{4,28}[a-z0-9]@(${domainPattern})$`);
  
  if (!regex.test(trimmed)) {
    return `Enter a valid ${domains[0]} address, for example name@${domains[0]}`;
  }
  if (trimmed.includes('..')) {
    return `Please use a ${domains[0]} address (name@${domains[0]})`;
  }
  return null;
};

export const validateHospitalEmail = (email) => {
  if (!email) return 'Email is required';
  const regex = /^[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]+\.[A-Za-z]{2,24}$/;
  if (!regex.test(email)) return 'Enter a valid email address';
  return null;
};

export const normalizePhone = (input) => {
  let digits = input.replace(/[\s-]/g, '');
  if (digits.startsWith('+91')) digits = digits.slice(3);
  else if (digits.startsWith('91') && digits.length === 12) digits = digits.slice(2);
  else if (digits.startsWith('0')) digits = digits.slice(1);
  return digits;
};

export const validatePhone = (phone) => {
  if (!phone) return 'Mobile number is required';
  const normalized = normalizePhone(phone);
  if (normalized.length !== 10) {
    return 'Enter a valid 10-digit Indian mobile number starting with 6, 7, 8 or 9';
  }
  if (!/^[6-9]\d{9}$/.test(normalized)) {
    return 'Enter a valid 10-digit Indian mobile number starting with 6, 7, 8 or 9';
  }
  return null;
};

export const validatePassword = (password, email = '') => {
  const checks = {
    length: password.length >= 8 && password.length <= 64,
    uppercase: /[A-Z]/.test(password),
    lowercase: /[a-z]/.test(password),
    number: /\d/.test(password),
    special: /[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(password),
    noSpaces: !/\s/.test(password),
    notCommon: !COMMON_PASSWORDS.has(password.toLowerCase()),
    notEmailPart: true
  };
  
  if (email) {
    const localPart = email.split('@')[0];
    if (localPart && localPart.length >= 4) {
      checks.notEmailPart = !password.toLowerCase().includes(localPart.toLowerCase());
    }
  }
  
  return checks;
};

export const getPasswordStrength = (checks) => {
  const required = ['length', 'uppercase', 'lowercase', 'number', 'special', 
    'noSpaces', 'notCommon', 'notEmailPart'];
  const allMet = required.every(k => checks[k]);
  if (!allMet) return 'weak';
  return checks.length && checks.length >= 12 ? 'strong' : 'medium';
};

export const validateName = (name) => {
  if (!name) return 'Full name is required';
  if (!/^[\p{L}][\p{L} .'-]{1,59}$/u.test(name)) {
    return 'Name must be 2-60 characters, letters, spaces, dots, apostrophes, hyphens only';
  }
  return null;
};

export const validateAge = (dob) => {
  if (!dob) return 'Date of birth is required';
  const today = new Date();
  const birth = new Date(dob);
  let age = today.getFullYear() - birth.getFullYear();
  const m = today.getMonth() - birth.getMonth();
  if (m < 0 || (m === 0 && today.getDate() < birth.getDate())) age--;
  if (age < 18) return 'You must be at least 18 years old';
  if (age > 65) return 'Maximum age for donors is 65 years';
  return null;
};

export const validateWeight = (weight) => {
  const w = parseFloat(weight);
  if (isNaN(w) || w < 30 || w > 200) return 'Weight must be between 30 and 200 kg';
  return null;
};

export const validateHospitalName = (name) => {
  if (!name) return 'Hospital name is required';
  if (name.length < 3 || name.length > 120) {
    return 'Hospital name must be 3-120 characters';
  }
  return null;
};

export const validateRegistrationNo = (regNo) => {
  if (!regNo) return 'Registration number is required';
  if (!/^[A-Za-z0-9][A-Za-z0-9/-]{4,29}$/.test(regNo)) {
    return 'Registration number must be 5-30 characters (letters, numbers, /, -)';
  }
  return null;
};

export const validateAddress = (address) => {
  if (!address) return 'Address is required';
  if (address.length < 10) return 'Address must be at least 10 characters';
  return null;
};

export const validateCity = (city) => {
  if (!city) return 'City is required';
  if (city.length < 2) return 'City must be at least 2 characters';
  return null;
};

/**
 * Get today's date in YYYY-MM-DD format in IST timezone
 * NEVER use toISOString() - between 00:00-05:30 IST it returns yesterday
 * PROMPT 3.1 PART 3
 */
export const todayIST = () => {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(new Date());
};

/**
 * Validate last donation date
 * @param {string} date - Date in YYYY-MM-DD format
 * @param {string} dateOfBirth - DOB in YYYY-MM-DD format
 * @returns {string|null} Error message or null if valid
 */
export const validateLastDonationDate = (date, dateOfBirth) => {
  if (!date) return null; // Not required if never donated

  const today = todayIST();
  
  // Check if date is in the future
  if (date > today) {
    return 'This date is in the future';
  }

  // Check if date is before 18th birthday
  if (dateOfBirth) {
    const dob = new Date(dateOfBirth + 'T00:00:00');
    const eighteenthBirthday = new Date(dob);
    eighteenthBirthday.setFullYear(eighteenthBirthday.getFullYear() + 18);
    const minDateStr = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(eighteenthBirthday);
    
    if (date < minDateStr) {
      return 'This is before you turned 18';
    }
  }

  return null;
};
