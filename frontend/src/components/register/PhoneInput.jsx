import { normalizePhone } from '../../lib/validation';
import { Check, Loader } from 'lucide-react';

export const PhoneInput = ({ value, onChange, error, checking, available }) => {
  const handleChange = (e) => {
    const normalized = normalizePhone(e.target.value);
    onChange(normalized);
  };

  return (
    <div>
      <label className="block text-sm mb-2">Mobile Number</label>
      <div className="relative">
        <div className="absolute left-4 top-1/2 -translate-y-1/2 text-white/60 font-mono">
          +91
        </div>
        <input
          type="tel"
          value={value}
          onChange={handleChange}
          placeholder="9876543210"
          maxLength={10}
          className={`w-full glass px-4 py-3 pl-16 rounded-2xl ${
            error ? 'border-crimson/50' : available ? 'border-teal/50' : ''
          }`}
          aria-invalid={!!error}
          aria-describedby={error ? 'phone-error' : undefined}
        />
        {checking && (
          <Loader className="absolute right-4 top-1/2 -translate-y-1/2 w-5 h-5 animate-spin text-gold" />
        )}
        {!checking && available && (
          <Check className="absolute right-4 top-1/2 -translate-y-1/2 w-5 h-5 text-teal" />
        )}
      </div>
      {error && (
        <p id="phone-error" className="text-xs text-crimson mt-1">
          {error}
        </p>
      )}
      {checking && (
        <p className="text-xs text-white/60 mt-1">Checking availability...</p>
      )}
      {!checking && available && (
        <p className="text-xs text-teal mt-1">✓ Available</p>
      )}
    </div>
  );
};