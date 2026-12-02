/**
 * Hospital Account Step - similar to donor but allows any valid email.
 */

import { useState } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { Link } from 'react-router-dom';
import { FormField } from '../form/FormField';
import { validateEmail, validatePassword, getPasswordStrength } from '../../lib/formValidation';

export const HospitalAccountStep = ({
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
    const result = validateEmail(value, false); // isDonor = false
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
      <Link to="/login" className="underline hover:text-white">Sign in instead</Link>.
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
        placeholder="hospital@example.com"
        autoFocus={focusField === 'email'}
        helpText="Official hospital email address"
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
        helpText="10-digit Indian mobile number"
      />

      <div>
        <label htmlFor="password" className="block text-sm mb-2">
          Password<span className="text-crimson ml-1">*</span>
        </label>
        <div className="relative">
          <input
            id="password"
            type={showPassword ? 'text' : 'password'}
            value={formData.password}
            onChange={(e) => onChange('password', e.target.value)}
            onBlur={() => onBlur('password')}
            className={`w-full glass px-4 py-3 pr-12 rounded-2xl ${
              touched.password && errors.password ? 'border border-crimson/50' : ''
            }`}
            required
            aria-required="true"
            autoFocus={focusField === 'password'}
          />
          <button
            type="button"
            onClick={() => setShowPassword(!showPassword)}
            className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
          >
            {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
          </button>
        </div>
        <div className="mt-2 grid grid-cols-2 gap-2 text-xs">
          <PasswordCheck met={passwordChecks.length} label="8-64 characters" />
          <PasswordCheck met={passwordChecks.uppercase} label="Uppercase" />
          <PasswordCheck met={passwordChecks.lowercase} label="Lowercase" />
          <PasswordCheck met={passwordChecks.number} label="Number" />
          <PasswordCheck met={passwordChecks.special} label="Special char" />
          <PasswordCheck met={passwordChecks.noSpaces} label="No spaces" />
        </div>
        <div className="mt-2 flex items-center gap-2 text-xs">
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
          <span className={`font-medium capitalize ${
            passwordStrength === 'weak' ? 'text-crimson' :
            passwordStrength === 'fair' ? 'text-gold' :
            passwordStrength === 'good' ? 'text-green-400' :
            'text-green-500'
          }`}>
            {passwordStrength}
          </span>
        </div>
      </div>

      <div>
        <label htmlFor="confirmPassword" className="block text-sm mb-2">
          Confirm Password<span className="text-crimson ml-1">*</span>
        </label>
        <div className="relative">
          <input
            id="confirmPassword"
            type={showConfirm ? 'text' : 'password'}
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            onBlur={() => onBlur('confirmPassword')}
            className={`w-full glass px-4 py-3 pr-12 rounded-2xl ${
              touched.confirmPassword && errors.confirmPassword ? 'border border-crimson/50' : ''
            }`}
            required
            autoFocus={focusField === 'confirmPassword'}
          />
          <button
            type="button"
            onClick={() => setShowConfirm(!showConfirm)}
            className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
          >
            {showConfirm ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
          </button>
        </div>
        {touched.confirmPassword && errors.confirmPassword && (
          <p className="text-xs text-crimson mt-1">{errors.confirmPassword}</p>
        )}
      </div>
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
  </div>
);
