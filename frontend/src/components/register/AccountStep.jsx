import { useState, useEffect } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { Link } from 'react-router-dom';
import { validateDonorEmail, validatePhone, validatePassword, getPasswordStrength } from '../../lib/validation';
import { useAvailability } from '../../hooks/useAvailability';
import { ValidatedInput } from './ValidatedInput';
import { PhoneInput } from './PhoneInput';
import { PasswordChecklist } from './PasswordChecklist';
import { PasswordStrength } from './PasswordStrength';

export const AccountStep = ({ formData, setFormData, isDonor = true }) => {
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [confirm, setConfirm] = useState('');
  const [errors, setErrors] = useState({});
  const [touched, setTouched] = useState({});
  const { checking, available, taken, checkAvailability } = useAvailability();

  const allowedDomains = 'gmail.com';
  const passwordChecks = validatePassword(formData.password, formData.email);
  const passwordStrength = getPasswordStrength(passwordChecks);

  useEffect(() => {
    if (touched.email && formData.email) {
      const err = isDonor 
        ? validateDonorEmail(formData.email, allowedDomains)
        : null;
      setErrors(prev => ({ ...prev, email: err }));
      if (!err) checkAvailability({ email: formData.email.trim().toLowerCase() });
    }
  }, [formData.email, touched.email]);

  useEffect(() => {
    if (touched.phone && formData.phone) {
      const err = validatePhone(formData.phone);
      setErrors(prev => ({ ...prev, phone: err }));
      if (!err) checkAvailability({ phone: formData.phone });
    }
  }, [formData.phone, touched.phone]);

  useEffect(() => {
    if (touched.password && formData.password) {
      const allMet = Object.values(passwordChecks).every(Boolean);
      setErrors(prev => ({ ...prev, password: allMet ? null : 'Password requirements not met' }));
    }
  }, [formData.password, touched.password]);

  useEffect(() => {
    if (touched.confirm && confirm) {
      setErrors(prev => ({ 
        ...prev, 
        confirm: confirm !== formData.password ? 'Passwords do not match' : null 
      }));
    }
  }, [confirm, formData.password, touched.confirm]);

  const takenError = (field) => {
    if (taken[field]) {
      const messages = {
        email: <span>This email is already registered. <Link to="/login" className="underline">Sign in instead</Link>.</span>,
        phone: 'This mobile number is already registered.'
      };
      return messages[field];
    }
    return null;
  };

  return (
    <div className="space-y-4">
      <h2 className="text-2xl font-bold mb-6">Create Account</h2>

      <ValidatedInput
        label="Email"
        type="email"
        value={formData.email}
        onChange={(v) => {
          setFormData({ ...formData, email: v });
          setTouched({ ...touched, email: true });
        }}
        error={errors.email || takenError('email')}
        checking={checking.email}
        available={available.email && !errors.email}
        placeholder={isDonor ? 'name@gmail.com' : 'hospital@example.com'}
      />

      <PhoneInput
        value={formData.phone}
        onChange={(v) => {
          setFormData({ ...formData, phone: v });
          setTouched({ ...touched, phone: true });
        }}
        error={errors.phone || takenError('phone')}
        checking={checking.phone}
        available={available.phone && !errors.phone}
      />

      <div>
        <label className="block text-sm mb-2">Password</label>
        <div className="relative">
          <input
            type={showPassword ? 'text' : 'password'}
            value={formData.password}
            onChange={(e) => {
              setFormData({ ...formData, password: e.target.value });
              setTouched({ ...touched, password: true });
            }}
            className="w-full glass px-4 py-3 pr-12 rounded-2xl"
          />
          <button
            type="button"
            onClick={() => setShowPassword(!showPassword)}
            className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
          >
            {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
          </button>
        </div>
        <PasswordChecklist checks={passwordChecks} />
        <PasswordStrength strength={passwordStrength} />
      </div>

      <div>
        <label className="block text-sm mb-2">Confirm Password</label>
        <div className="relative">
          <input
            type={showConfirm ? 'text' : 'password'}
            value={confirm}
            onChange={(e) => {
              setConfirm(e.target.value);
              setTouched({ ...touched, confirm: true });
            }}
            className={`w-full glass px-4 py-3 pr-12 rounded-2xl ${
              errors.confirm ? 'border-crimson/50' : ''
            }`}
          />
          <button
            type="button"
            onClick={() => setShowConfirm(!showConfirm)}
            className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
          >
            {showConfirm ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
          </button>
        </div>
        {errors.confirm && (
          <p className="text-xs text-crimson mt-1">{errors.confirm}</p>
        )}
      </div>
    </div>
  );
};