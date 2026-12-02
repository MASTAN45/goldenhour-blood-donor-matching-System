/**
 * Tests for form validation module (E requirement)
 */

import { describe, it, expect } from 'vitest';
import {
  validateEmail,
  validatePhone,
  validatePassword,
  getPasswordStrength,
  validateName,
  validateDateOfBirth,
  validateWeight,
  validateBloodGroup,
  validateConfirmPassword,
  validateHospitalName,
  validateRegistrationNo,
  validatePincode
} from './formValidation';

describe('Email Validation', () => {
  it('detects missing email', () => {
    const result = validateEmail('', true);
    expect(result.error).toBe('Enter your email address');
  });

  it('detects missing @ symbol', () => {
    const result = validateEmail('testgmail.com', true);
    expect(result.error).toBe('An email address needs an @ symbol');
  });

  it('detects consecutive dots', () => {
    const result = validateEmail('test..name@gmail.com', true);
    expect(result.error).toBeTruthy();
  });

  it('detects common typos in Gmail domain', () => {
    const result = validateEmail('test@gmial.com', true);
    expect(result.typoSuggestion).toContain('gmail.com');
    expect(result.correctedEmail).toBe('test@gmail.com');
  });

  it('accepts valid Gmail for donors', () => {
    const result = validateEmail('validname@gmail.com', true);
    expect(result.error).toBeNull();
  });

  it('rejects non-Gmail for donors', () => {
    const result = validateEmail('test@yahoo.com', true);
    expect(result.error).toBeTruthy();
  });

  it('accepts any valid email for hospitals', () => {
    const result = validateEmail('hospital@example.com', false);
    expect(result.error).toBeNull();
  });
});

describe('Phone Validation', () => {
  it('detects missing phone', () => {
    const error = validatePhone('');
    expect(error).toBe('Enter your mobile number');
  });

  it('accepts valid 10-digit number starting with 6', () => {
    const error = validatePhone('6123456789');
    expect(error).toBeNull();
  });

  it('accepts valid number starting with 9', () => {
    const error = validatePhone('9876543210');
    expect(error).toBeNull();
  });

  it('rejects number not starting with 6-9', () => {
    const error = validatePhone('5123456789');
    expect(error).toBeTruthy();
  });

  it('rejects number with incorrect length', () => {
    const error = validatePhone('912345678'); // 9 digits
    expect(error).toBeTruthy();
  });

  it('rejects number with non-digits', () => {
    const error = validatePhone('91234abc89');
    expect(error).toBeTruthy();
  });
});

describe('Password Validation', () => {
  it('validates all password requirements', () => {
    const checks = validatePassword('Test@1234', 'user@gmail.com');
    expect(checks.length).toBe(true);
    expect(checks.uppercase).toBe(true);
    expect(checks.lowercase).toBe(true);
    expect(checks.number).toBe(true);
    expect(checks.special).toBe(true);
    expect(checks.noSpaces).toBe(true);
    expect(checks.notCommon).toBe(true);
    expect(checks.notEmailPart).toBe(true);
  });

  it('detects missing uppercase', () => {
    const checks = validatePassword('test@1234');
    expect(checks.uppercase).toBe(false);
  });

  it('detects missing lowercase', () => {
    const checks = validatePassword('TEST@1234');
    expect(checks.lowercase).toBe(false);
  });

  it('detects missing number', () => {
    const checks = validatePassword('Test@abcd');
    expect(checks.number).toBe(false);
  });

  it('detects missing special character', () => {
    const checks = validatePassword('Test1234');
    expect(checks.special).toBe(false);
  });

  it('detects spaces', () => {
    const checks = validatePassword('Test @1234');
    expect(checks.noSpaces).toBe(false);
  });

  it('detects common passwords', () => {
    const checks = validatePassword('password');
    expect(checks.notCommon).toBe(false);
  });

  it('detects password containing email part', () => {
    const checks = validatePassword('testuser123@', 'testuser@gmail.com');
    expect(checks.notEmailPart).toBe(false);
  });

  it('detects short password', () => {
    const checks = validatePassword('Test@1');
    expect(checks.length).toBe(false);
  });

  it('detects too long password', () => {
    const checks = validatePassword('A'.repeat(65) + '@1');
    expect(checks.length).toBe(false);
  });
});

describe('Password Strength', () => {
  it('returns weak for passwords not meeting requirements', () => {
    const checks = validatePassword('test');
    const strength = getPasswordStrength(checks, 'test');
    expect(strength).toBe('weak');
  });

  it('returns fair for short valid password', () => {
    const checks = validatePassword('Test@123');
    const strength = getPasswordStrength(checks, 'Test@123');
    expect(strength).toBe('fair');
  });

  it('returns good for medium valid password', () => {
    const checks = validatePassword('Test@12345');
    const strength = getPasswordStrength(checks, 'Test@12345');
    expect(strength).toBe('good');
  });

  it('returns strong for long valid password', () => {
    const checks = validatePassword('Test@1234567');
    const strength = getPasswordStrength(checks, 'Test@1234567');
    expect(strength).toBe('strong');
  });
});

describe('Confirm Password Validation', () => {
  it('detects empty confirm password', () => {
    const error = validateConfirmPassword('Test@123', '');
    expect(error).toBe('Confirm your password');
  });

  it('detects password mismatch', () => {
    const error = validateConfirmPassword('Test@123', 'Test@124');
    expect(error).toBe('Passwords do not match');
  });

  it('accepts matching passwords', () => {
    const error = validateConfirmPassword('Test@123', 'Test@123');
    expect(error).toBeNull();
  });
});

describe('Name Validation', () => {
  it('detects empty name', () => {
    const error = validateName('');
    expect(error).toBe('Enter your full name');
  });

  it('detects name too short', () => {
    const error = validateName('A');
    expect(error).toBeTruthy();
  });

  it('detects name too long', () => {
    const error = validateName('A'.repeat(61));
    expect(error).toBeTruthy();
  });

  it('accepts valid name with spaces', () => {
    const error = validateName('John Doe');
    expect(error).toBeNull();
  });

  it('accepts name with apostrophes', () => {
    const error = validateName("O'Brien");
    expect(error).toBeNull();
  });
});

describe('Date of Birth Validation', () => {
  it('detects missing date', () => {
    const error = validateDateOfBirth('');
    expect(error).toBe('Enter your date of birth');
  });

  it('detects age under 18', () => {
    const date = new Date();
    date.setFullYear(date.getFullYear() - 17);
    const error = validateDateOfBirth(date.toISOString().split('T')[0]);
    expect(error).toBe('You must be at least 18 years old');
  });

  it('detects age over 65', () => {
    const date = new Date();
    date.setFullYear(date.getFullYear() - 66);
    const error = validateDateOfBirth(date.toISOString().split('T')[0]);
    expect(error).toBe('Maximum age for donors is 65 years');
  });

  it('accepts valid age', () => {
    const date = new Date();
    date.setFullYear(date.getFullYear() - 30);
    const error = validateDateOfBirth(date.toISOString().split('T')[0]);
    expect(error).toBeNull();
  });
});

describe('Weight Validation', () => {
  it('detects missing weight', () => {
    const error = validateWeight('');
    expect(error).toBe('Enter your weight');
  });

  it('detects weight too low', () => {
    const error = validateWeight(44);
    expect(error).toBeTruthy();
  });

  it('detects weight too high', () => {
    const error = validateWeight(201);
    expect(error).toBeTruthy();
  });

  it('accepts valid weight', () => {
    const error = validateWeight(70);
    expect(error).toBeNull();
  });
});

describe('Blood Group Validation', () => {
  it('detects missing blood group', () => {
    const error = validateBloodGroup('');
    expect(error).toBe('Select your blood group');
  });

  it('detects invalid blood group', () => {
    const error = validateBloodGroup('INVALID');
    expect(error).toBeTruthy();
  });

  it('accepts valid blood groups', () => {
    const groups = ['A_POSITIVE', 'A_NEGATIVE', 'B_POSITIVE', 'B_NEGATIVE', 
                    'AB_POSITIVE', 'AB_NEGATIVE', 'O_POSITIVE', 'O_NEGATIVE'];
    groups.forEach(group => {
      const error = validateBloodGroup(group);
      expect(error).toBeNull();
    });
  });
});

describe('Hospital Validations', () => {
  it('validates hospital name', () => {
    expect(validateHospitalName('')).toBe('Enter your hospital name');
    expect(validateHospitalName('AB')).toBeTruthy(); // Too short
    expect(validateHospitalName('Valid Hospital Name')).toBeNull();
  });

  it('validates registration number', () => {
    expect(validateRegistrationNo('')).toBe('Enter registration number');
    expect(validateRegistrationNo('ABC')).toBeTruthy(); // Too short
    expect(validateRegistrationNo('ABC/2023/12345')).toBeNull();
  });

  it('validates pincode', () => {
    expect(validatePincode('')).toBe('Enter pincode');
    expect(validatePincode('12345')).toBeTruthy(); // 5 digits
    expect(validatePincode('1234567')).toBeTruthy(); // 7 digits
    expect(validatePincode('523001')).toBeNull();
    expect(validatePincode('abcdef')).toBeTruthy(); // Non-digits
  });
});
