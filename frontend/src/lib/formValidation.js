/**
 * Shared form validation and gating mechanism for all multi-field forms.
 * Implements PROMPT 3 A0: required-field gating with comprehensive feedback.
 */

const COMMON_PASSWORDS = new Set([
  'password', 'password1', 'password@123', 'password@1234', 'admin@123',
  'qwerty123', 'welcome123', 'welcome@123', 'letmein123', 'iloveyou1',
  '12345678', '123456789', 'abcd1234', 'abc@1234'
]);

const EMAIL_TYPOS = {
  'gmial.com': 'gmail.com',
  'gmal.com': 'gmail.com',
  'gamil.com': 'gmail.com',
  'gmail.con': 'gmail.com',
  'gnail.com': 'gmail.com',
  'gmaill.com': 'gmail.com'
};

// Email validation with typo detection
export const validateEmail = (email, isDonor = true, allowedDomains = 'gmail.com') => {
  if (!email || !email.trim()) {
    return { error: 'Enter your email address', typoSuggestion: null };
  }

  const trimmed = email.trim().toLowerCase();
  
  if (!trimmed.includes('@')) {
    return { error: 'An email address needs an @ symbol', typoSuggestion: null };
  }

  const parts = trimmed.split('@');
  if (parts.length !== 2) {
    return { error: 'Enter a valid email address', typoSuggestion: null };
  }

  const [localPart, domain] = parts;

  // Check for consecutive dots
  if (trimmed.includes('..')) {
    return { error: 'Email addresses cannot contain consecutive dots', typoSuggestion: null };
  }

  // Check for typos in common domains
  const typoSuggestion = EMAIL_TYPOS[domain];
  if (typoSuggestion && isDonor) {
    return { 
      error: null, 
      typoSuggestion: `Did you mean ${localPart}@${typoSuggestion}?`,
      correctedEmail: `${localPart}@${typoSuggestion}`
    };
  }

  if (isDonor) {
    const domains = allowedDomains.split(',').map(d => d.trim());
    if (!domains.includes(domain)) {
      return { 
        error: `Enter a valid ${domains[0]} address, for example name@${domains[0]}`, 
        typoSuggestion: null 
      };
    }
    
    // Validate local part for Gmail
    if (!/^[a-z0-9][a-z0-9.]{4,28}[a-z0-9]$/.test(localPart)) {
      return { 
        error: `Enter a valid ${domains[0]} address`, 
        typoSuggestion: null 
      };
    }
  } else {
    // Hospital email validation
    if (!/^[A-Za-z0-9._%+-]{1,64}$/.test(localPart)) {
      return { error: 'Enter a valid email address', typoSuggestion: null };
    }
    if (!/^[A-Za-z0-9.-]+\.[A-Za-z]{2,24}$/.test(domain)) {
      return { error: 'Enter a valid email address', typoSuggestion: null };
    }
  }

  return { error: null, typoSuggestion: null };
};

// Mobile number validation
export const normalizePhone = (input) => {
  let digits = input.replace(/[\s-]/g, '');
  if (digits.startsWith('+91')) digits = digits.slice(3);
  else if (digits.startsWith('91') && digits.length === 12) digits = digits.slice(2);
  else if (digits.startsWith('0')) digits = digits.slice(1);
  return digits;
};

export const validatePhone = (phone) => {
  if (!phone || !phone.trim()) {
    return 'Enter your mobile number';
  }

  const normalized = normalizePhone(phone);
  
  if (!/^\d+$/.test(normalized)) {
    return 'Mobile number must contain only digits';
  }

  if (normalized.length !== 10) {
    return 'Enter a valid 10-digit mobile number';
  }

  if (!/^[6-9]/.test(normalized)) {
    return 'Mobile number must start with 6, 7, 8 or 9';
  }

  return null;
};

// Password validation with detailed checklist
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

export const getPasswordStrength = (checks, password) => {
  const required = ['length', 'uppercase', 'lowercase', 'number', 'special', 
    'noSpaces', 'notCommon', 'notEmailPart'];
  const allMet = required.every(k => checks[k]);
  
  if (!allMet) return 'weak';
  if (password.length < 10) return 'fair';
  if (password.length < 12) return 'good';
  return 'strong';
};

export const getPasswordError = (checks) => {
  const failedChecks = [];
  if (!checks.length) failedChecks.push('8 to 64 characters');
  if (!checks.uppercase) failedChecks.push('uppercase letter');
  if (!checks.lowercase) failedChecks.push('lowercase letter');
  if (!checks.number) failedChecks.push('number');
  if (!checks.special) failedChecks.push('special character');
  if (!checks.noSpaces) failedChecks.push('no spaces');
  if (!checks.notCommon) failedChecks.push('not a common password');
  if (!checks.notEmailPart) failedChecks.push('not contain your email');

  if (failedChecks.length === 0) return null;
  return `Password must include: ${failedChecks.join(', ')}`;
};

// Confirm password validation
export const validateConfirmPassword = (password, confirmPassword) => {
  if (!confirmPassword || !confirmPassword.trim()) {
    return 'Confirm your password';
  }
  if (password !== confirmPassword) {
    return 'Passwords do not match';
  }
  return null;
};

// Name validation
export const validateName = (name) => {
  if (!name || !name.trim()) {
    return 'Enter your full name';
  }
  const trimmed = name.trim();
  if (trimmed.length < 2) {
    return 'Name must be at least 2 characters';
  }
  if (trimmed.length > 60) {
    return 'Name must be at most 60 characters';
  }
  if (!/^[\p{L}][\p{L} .'-]*$/u.test(trimmed)) {
    return 'Name can only contain letters, spaces, dots, apostrophes and hyphens';
  }
  return null;
};

// Date of birth validation
export const validateDateOfBirth = (dob) => {
  if (!dob) {
    return 'Enter your date of birth';
  }

  const today = new Date();
  const birth = new Date(dob);
  
  if (isNaN(birth.getTime())) {
    return 'Enter a valid date';
  }

  let age = today.getFullYear() - birth.getFullYear();
  const m = today.getMonth() - birth.getMonth();
  if (m < 0 || (m === 0 && today.getDate() < birth.getDate())) {
    age--;
  }

  if (age < 18) {
    return 'You must be at least 18 years old';
  }
  if (age > 65) {
    return 'Maximum age for donors is 65 years';
  }

  return null;
};

// Gender validation
export const validateGender = (gender) => {
  if (!gender) {
    return 'Select your gender';
  }
  if (!['MALE', 'FEMALE', 'OTHER'].includes(gender)) {
    return 'Select a valid gender';
  }
  return null;
};

// Weight validation
export const validateWeight = (weight) => {
  if (!weight || weight === '') {
    return 'Enter your weight';
  }
  const w = parseFloat(weight);
  if (isNaN(w)) {
    return 'Enter a valid weight';
  }
  if (w < 45) {
    return 'Minimum weight for blood donation is 45 kg';
  }
  if (w > 200) {
    return 'Enter a weight under 200 kg';
  }
  return null;
};

// Blood group validation
export const validateBloodGroup = (bloodGroup) => {
  if (!bloodGroup) {
    return 'Select your blood group';
  }
  const valid = ['A_POSITIVE', 'A_NEGATIVE', 'B_POSITIVE', 'B_NEGATIVE', 
                 'AB_POSITIVE', 'AB_NEGATIVE', 'O_POSITIVE', 'O_NEGATIVE'];
  if (!valid.includes(bloodGroup)) {
    return 'Select a valid blood group';
  }
  return null;
};

// Health declaration validation
export const validateHealthDeclaration = (value) => {
  if (value === null || value === undefined) {
    return 'Please confirm your health declaration';
  }
  // value can be true or false, both are valid
  return null;
};

export const validatePrivacyConsent = (accepted) => {
  if (accepted !== true) {
    return 'Please accept the Privacy Policy, Health Data & Location Consent to register';
  }
  return null;
};

// Last donation date validation (PROMPT 3.1 PART 3: IST-aware)
export const validateLastDonation = (date, neverDonated, dateOfBirth) => {
  if (neverDonated) return null;
  
  if (!date) {
    return 'Please select an option';
  }

  // Use IST-aware validation
  const todayIST = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(new Date());
  
  if (date > todayIST) {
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

// Hospital-specific validations
export const validateHospitalName = (name) => {
  if (!name || !name.trim()) {
    return 'Enter your hospital name';
  }
  const trimmed = name.trim();
  if (trimmed.length < 3) {
    return 'Hospital name must be at least 3 characters';
  }
  if (trimmed.length > 120) {
    return 'Hospital name must be at most 120 characters';
  }
  return null;
};

export const validateHospitalType = (type) => {
  if (!type) {
    return 'Select hospital type';
  }
  const valid = ['GOVERNMENT', 'PRIVATE', 'TRUST', 'BLOOD_BANK'];
  if (!valid.includes(type)) {
    return 'Select a valid hospital type';
  }
  return null;
};

export const validateRegistrationNo = (regNo) => {
  if (!regNo || !regNo.trim()) {
    return 'Enter registration number';
  }
  const trimmed = regNo.trim();
  if (!/^[A-Za-z0-9][A-Za-z0-9/-]{4,29}$/.test(trimmed)) {
    return 'Registration number must be 5-30 characters (letters, numbers, /, -)';
  }
  return null;
};

export const validateAddress = (address) => {
  if (!address || !address.trim()) {
    return 'Enter hospital address';
  }
  if (address.trim().length < 10) {
    return 'Address must be at least 10 characters';
  }
  return null;
};

export const validateCity = (city) => {
  if (!city || !city.trim()) {
    return 'Enter city';
  }
  if (city.trim().length < 2) {
    return 'City must be at least 2 characters';
  }
  return null;
};

export const validateState = (state) => {
  if (!state || !state.trim()) {
    return 'Enter state';
  }
  return null;
};

export const validatePincode = (pincode) => {
  if (!pincode || !pincode.trim()) {
    return 'Enter pincode';
  }
  if (!/^\d{6}$/.test(pincode.trim())) {
    return 'Pincode must be 6 digits';
  }
  return null;
};

export const validateLocation = (latitude, longitude) => {
  if (latitude === null || latitude === undefined || longitude === null || longitude === undefined) {
    return 'Select a location on the map';
  }
  return null;
};

/**
 * Validate all fields in a step and return errors and a summary.
 * Returns { errors: {fieldName: errorMessage}, summary: string, firstErrorField: string }
 */
export const validateStep = (stepFields, values, isDonor = true, allowedDomains = 'gmail.com') => {
  const errors = {};
  const fieldLabels = {
    email: 'email',
    phone: 'mobile number',
    password: 'password',
    confirmPassword: 'password confirmation',
    fullName: 'full name',
    dateOfBirth: 'date of birth',
    gender: 'gender',
    weightKg: 'weight',
    bloodGroup: 'blood group',
    healthDeclarationOk: 'health declaration',
    lastDonationDate: 'last donation date',
    hospitalName: 'hospital name',
    type: 'hospital type',
    registrationNo: 'registration number',
    address: 'address',
    city: 'city',
    state: 'state',
    pincode: 'pincode',
    latitude: 'location',
    longitude: 'location'
  };

  stepFields.forEach(field => {
    let error = null;

    switch (field) {
      case 'email':
        const emailResult = validateEmail(values.email, isDonor, allowedDomains);
        error = emailResult.error;
        break;
      case 'phone':
        error = validatePhone(values.phone);
        break;
      case 'password':
        const checks = validatePassword(values.password, values.email);
        error = getPasswordError(checks);
        break;
      case 'confirmPassword':
        error = validateConfirmPassword(values.password, values.confirmPassword);
        break;
      case 'fullName':
        error = validateName(values.fullName);
        break;
      case 'dateOfBirth':
        error = validateDateOfBirth(values.dateOfBirth);
        break;
      case 'gender':
        error = validateGender(values.gender);
        break;
      case 'weightKg':
        error = validateWeight(values.weightKg);
        break;
      case 'bloodGroup':
        error = validateBloodGroup(values.bloodGroup);
        break;
      case 'healthDeclarationOk':
        error = validateHealthDeclaration(values.healthDeclarationOk);
        break;
      case 'lastDonationDate':
        error = validateLastDonation(values.lastDonationDate, values.neverDonated, values.dateOfBirth);
        break;
      case 'hospitalName':
        error = validateHospitalName(values.hospitalName);
        break;
      case 'type':
        error = validateHospitalType(values.type);
        break;
      case 'registrationNo':
        error = validateRegistrationNo(values.registrationNo);
        break;
      case 'address':
        error = validateAddress(values.address);
        break;
      case 'city':
        error = validateCity(values.city);
        break;
      case 'state':
        error = validateState(values.state);
        break;
      case 'pincode':
        error = validatePincode(values.pincode);
        break;
      case 'latitude':
      case 'longitude':
        if (!errors.location) {
          error = validateLocation(values.latitude, values.longitude);
          if (error) errors.location = error;
        }
        break;
      case 'privacyConsentAccepted':
        error = validatePrivacyConsent(values.privacyConsentAccepted);
        break;
      default:
        break;
    }

    if (error && field !== 'latitude' && field !== 'longitude') {
      errors[field] = error;
    }
  });

  const errorCount = Object.keys(errors).length;
  let summary = '';
  let firstErrorField = null;

  if (errorCount > 0) {
    firstErrorField = Object.keys(errors)[0];
    if (errorCount === 1) {
      summary = `Please complete 1 field before continuing`;
    } else {
      summary = `Please complete ${errorCount} fields before continuing`;
    }
  }

  return { errors, summary, firstErrorField, errorCount };
};

/**
 * Count how many required fields are completed in a step
 */
export const countCompletedFields = (stepFields, values, isDonor = true, allowedDomains = 'gmail.com') => {
  let completed = 0;
  const total = stepFields.length;

  stepFields.forEach(field => {
    let isValid = false;

    switch (field) {
      case 'email':
        const emailResult = validateEmail(values.email, isDonor, allowedDomains);
        isValid = !emailResult.error;
        break;
      case 'phone':
        isValid = !validatePhone(values.phone);
        break;
      case 'password':
        const checks = validatePassword(values.password, values.email);
        isValid = !getPasswordError(checks);
        break;
      case 'confirmPassword':
        isValid = !validateConfirmPassword(values.password, values.confirmPassword);
        break;
      case 'fullName':
        isValid = !validateName(values.fullName);
        break;
      case 'dateOfBirth':
        isValid = !validateDateOfBirth(values.dateOfBirth);
        break;
      case 'gender':
        isValid = !validateGender(values.gender);
        break;
      case 'weightKg':
        isValid = !validateWeight(values.weightKg);
        break;
      case 'bloodGroup':
        isValid = !validateBloodGroup(values.bloodGroup);
        break;
      case 'healthDeclarationOk':
        isValid = values.healthDeclarationOk !== null && values.healthDeclarationOk !== undefined;
        break;
      case 'lastDonationDate':
        isValid = !validateLastDonation(values.lastDonationDate, values.neverDonated, values.dateOfBirth);
        break;
      case 'hospitalName':
        isValid = !validateHospitalName(values.hospitalName);
        break;
      case 'type':
        isValid = !validateHospitalType(values.type);
        break;
      case 'registrationNo':
        isValid = !validateRegistrationNo(values.registrationNo);
        break;
      case 'address':
        isValid = !validateAddress(values.address);
        break;
      case 'city':
        isValid = !validateCity(values.city);
        break;
      case 'state':
        isValid = !validateState(values.state);
        break;
      case 'pincode':
        isValid = !validatePincode(values.pincode);
        break;
      case 'latitude':
      case 'longitude':
        isValid = !validateLocation(values.latitude, values.longitude);
        break;
      case 'privacyConsentAccepted':
        isValid = values.privacyConsentAccepted === true;
        break;
      default:
        break;
    }

    if (isValid) completed++;
  });

  return { completed, total };
};
