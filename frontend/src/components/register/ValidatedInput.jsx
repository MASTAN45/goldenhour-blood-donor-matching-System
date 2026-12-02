import { Check, Loader } from 'lucide-react';

export const ValidatedInput = ({ 
  label, type = 'text', value, onChange, error, 
  checking, available, placeholder, ...props 
}) => {
  return (
    <div>
      <label className="block text-sm mb-2">{label}</label>
      <div className="relative">
        <input
          type={type}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          placeholder={placeholder}
          className={`w-full glass px-4 py-3 rounded-2xl ${
            error ? 'border-crimson/50' : available ? 'border-teal/50' : ''
          }`}
          aria-invalid={!!error}
          aria-describedby={error ? `${label}-error` : undefined}
          {...props}
        />
        {checking && (
          <Loader className="absolute right-4 top-1/2 -translate-y-1/2 w-5 h-5 animate-spin text-gold" />
        )}
        {!checking && available && (
          <Check className="absolute right-4 top-1/2 -translate-y-1/2 w-5 h-5 text-teal" />
        )}
      </div>
      {error && (
        <p id={`${label}-error`} className="text-xs text-crimson mt-1">
          {error}
        </p>
      )}
      {checking && (
        <p className="text-xs text-white/60 mt-1">Checking...</p>
      )}
      {!checking && available && (
        <p className="text-xs text-teal mt-1">✓ Available</p>
      )}
    </div>
  );
};