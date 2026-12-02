/**
 * Donor Account Step with comprehensive validation and typo detection.
 * Implements PROMPT 3 A and A0 requirements.
 */

import { useState } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { Link } from 'react-router-dom';
import { FormField } from '../form/FormField';
import { validateEmail, validatePassword, getPasswordStrength } from '../../lib/formValidation';

export const DonorAccountStep = ({
  formData,
  confirmPassword,
  setConfirmPassword,
  onChange,
  onBlur,
  errors,
  touched,
  checking,
  available,
  taken,
  focusField
}) => {
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [typoSuggestion, setTypoSuggestion] = useState(null);
  const [correctedEmail, setCorrectedEmail] = useState(null);

  const handleEmailChange = (value) => {
    onChange('email', value);
    
    // Check for typos
    const result = validateEmail(value, true);
    if (result.typoSuggestion) {
      setTypoSuggestion(result.typoSuggestion);
      setCorrectedEmail(result.correctedEmail);
    } else {
      setTypoSuggestion(null);
      setCorrectedEmail(null);
    }
  };

  const handleTypoFix = () => {
    if (correctedEmail) {
      onChange('email', correctedEmail);
      setTypoSuggestion(null);
      setCorrectedEmail(null);
    }
  };

  const passwordChecks = validatePassword(formData.password, formData.email);
  const passwordStrength = getPasswordStrength(passwordChecks, formData.password);

  const takenEmailError = taken.email ? (
    <span>
      This email is already registered.{' '}
      <Link to="/login" className="underline hover:text-white">
        Sign in instead
      </Link>
      .
    </span>
  ) : null;

  const takenPhoneError = taken.phone ? 'This mobile number is already registered.' : null;

  return (
    <div className="space-y-4">
      <FormField
        label="Email"
        name="email"
        type="email"
        value={formData.email}
        onChange={handleEmailChange}
        onBlur={() => onBlur('email')}
        error={errors.email || takenEmailError}
        touched={touched.email}
        required
        checking={checking.email}
        available={available.email}
        typoSuggestion={typoSuggestion}
        onTypoFix={handleTypoFix}
        placeholder="name@gmail.com"
        autoFocus={focusField === 'email'}
        helpText="For donors, we only accept Gmail addresses"
      />

      <FormField
        label="Mobile Number"
        name="phone"
        type="tel"
        value={formData.phone}
        onChange={(value) => onChange('phone', value)}
        onBlur={() => onBlur('phone')}
        error={errors.phone || takenPhoneError}
        touched={touched.phone}
        required
        checking={checking.phone}
        available={available.phone}
        placeholder="+91"
        autoFocus={focusField === 'phone'}
        helpText="10-digit Indian mobile number starting with 6, 7, 8 or 9"
      />

      <div>
        <label htmlFor="password" className="block text-sm mb-2">
          Password
          <span className="text-crimson ml-1" aria-label="required">*</span>
        </label>
        <div className="relative">
          <input
            id="password"
            name="password"
            type={showPassword ? 'text' : 'password'}
            value={formData.password}
            onChange={(e) => onChange('password', e.target.value)}
            onBlur={() => onBlur('password')}
            className={`w-full glass px-4 py-3 pr-12 rounded-2xl ${
              touched.password && errors.password ? 'border border-crimson/50' : ''
            }`}
            required
            aria-required="true"
            aria-invalid={touched.password && errors.password}
            aria-describedby="password-checklist"
            autoFocus={focusField === 'password'}
          />
          <button
            type="button"
            onClick={() => setShowPassword(!showPassword)}
            className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
            aria-label={showPassword ? 'Hide password' : 'Show password'}
          >
            {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
          </button>
        </div>

        {/* Password checklist */}
        <div id="password-checklist" className="mt-2 space-y-1 text-xs">
          <div className="grid grid-cols-2 gap-2">
            <PasswordCheck met={passwordChecks.length} label="8 to 64 characters" />
            <PasswordCheck met={passwordChecks.uppercase} label="Uppercase letter" />
            <PasswordCheck met={passwordChecks.lowercase} label="Lowercase letter" />
            <PasswordCheck met={passwordChecks.number} label="Number" />
            <PasswordCheck met={passwordChecks.special} label="Special character" />
            <PasswordCheck met={passwordChecks.noSpaces} label="No spaces" />
            <PasswordCheck met={passwordChecks.notCommon} label="Not common password" />
            <PasswordCheck met={passwordChecks.notEmailPart} label="Not from email" />
          </div>
        </div>

        {/* Password strength meter */}
        <div className="mt-2">
          <div className="flex items-center gap-2 text-xs">
            <span className="text-white/60">Strength:</span>
            <div className="flex-1 h-2 bg-white/20 rounded-full overflow-hidden">
              <div
                className={`h-full transition-all ${
                  passwordStrength === 'weak' ? 'w-1/4 bg-crimson' :
                  passwordStrength === 'fair' ? 'w-2/4 bg-gold' :
                  passwordStrength === 'good' ? 'w-3/4 bg-green-400' :
                  'w-full bg-green-500'
                }`}
              />
            </div>
            <span className={`font-medium ${
              passwordStrength === 'weak' ? 'text-crimson' :
              passwordStrength === 'fair' ? 'text-gold' :
              passwordStrength === 'good' ? 'text-green-400' :
              'text-green-500'
            }`}>
              {passwordStrength.charAt(0).toUpperCase() + passwordStrength.slice(1)}
            </span>
          </div>
        </div>
      </div>

      <FormField
        label="Confirm Password"
        name="confirmPassword"
        type={showConfirm ? 'text' : 'password'}
        value={confirmPassword}
        onChange={(value) => setConfirmPassword(value)}
        onBlur={() => onBlur('confirmPassword')}
        error={errors.confirmPassword}
        touched={touched.confirmPassword}
        required
        autoFocus={focusField === 'confirmPassword'}
      >
        <div className="relative">
          <input
            id="confirmPassword"
            name="confirmPassword"
            type={showConfirm ? 'text' : 'password'}
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            onBlur={() => onBlur('confirmPassword')}
            className="w-full bg-transparent outline-none"
            required
            aria-required="true"
            autoFocus={focusField === 'confirmPassword'}
          />
          <button
            type="button"
            onClick={() => setShowConfirm(!showConfirm)}
            className="absolute right-0 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
            aria-label={showConfirm ? 'Hide password' : 'Show password'}
          >
            {showConfirm ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
          </button>
        </div>
      </FormField>
    </div>
  );
};

const PasswordCheck = ({ met, label }) => (
  <div className={`flex items-center gap-1 ${met ? 'text-green-500' : 'text-white/40'}`}>
    <div className={`w-3 h-3 rounded-full border flex items-center justify-center ${
      met ? 'bg-green-500 border-green-500' : 'border-white/40'
    }`}>
      {met && <div className="w-1.5 h-1.5 bg-white rounded-full" />}
    </div>
    <span>{label}</span>
    {met && <span className="ml-auto text-white/60 text-xs">Satisfied</span>}
  </div>
);
