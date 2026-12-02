/**
 * Shared FormField component with validation, error display, and accessibility.
 * Implements PROMPT 3 A0 requirements.
 */

import { useEffect, useRef } from 'react';
import { AlertCircle, Check, Loader2 } from 'lucide-react';

export const FormField = ({
  label,
  name,
  type = 'text',
  value,
  onChange,
  onBlur,
  error,
  touched,
  required = false,
  checking = false,
  available = false,
  typoSuggestion = null,
  onTypoFix = null,
  placeholder = '',
  autoFocus = false,
  children,
  helpText = null,
  disabled = false,
  className = ''
}) => {
  const inputRef = useRef(null);
  const showError = touched && error;
  const showSuccess = touched && !error && !checking && available;

  useEffect(() => {
    if (autoFocus && inputRef.current) {
      inputRef.current.focus();
      inputRef.current.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }
  }, [autoFocus]);

  const inputClasses = `
    w-full glass px-4 py-3 rounded-2xl
    ${showError ? 'border border-crimson/50 focus:border-crimson' : ''}
    ${showSuccess ? 'border border-green-500/50' : ''}
    ${disabled ? 'opacity-50 cursor-not-allowed' : ''}
    ${className}
  `;

  return (
    <div className="space-y-1">
      <label htmlFor={name} className="block text-sm">
        {label}
        {required && <span className="text-crimson ml-1" aria-label="required">*</span>}
        {!required && <span className="text-white/40 ml-1">(optional)</span>}
      </label>

      <div className="relative">
        {children ? (
          <div ref={inputRef} className={inputClasses}>
            {children}
          </div>
        ) : (
          <input
            ref={inputRef}
            id={name}
            name={name}
            type={type}
            value={value || ''}
            onChange={(e) => onChange(e.target.value)}
            onBlur={onBlur}
            placeholder={placeholder}
            disabled={disabled}
            required={required}
            aria-required={required}
            aria-invalid={showError}
            aria-describedby={showError ? `${name}-error` : helpText ? `${name}-help` : undefined}
            className={inputClasses}
          />
        )}

        {/* Status icons */}
        <div className="absolute right-4 top-1/2 -translate-y-1/2 flex items-center gap-2">
          {checking && (
            <Loader2 className="w-5 h-5 text-white/60 animate-spin" aria-label="Checking availability" />
          )}
          {showSuccess && (
            <Check className="w-5 h-5 text-green-500" aria-label="Valid" />
          )}
        </div>
      </div>

      {/* Error message */}
      {showError && (
        <div id={`${name}-error`} className="flex items-start gap-2 text-xs text-crimson" role="alert">
          <AlertCircle className="w-4 h-4 flex-shrink-0 mt-0.5" />
          <span>{error}</span>
        </div>
      )}

      {/* Typo suggestion */}
      {typoSuggestion && !showError && (
        <div className="text-xs text-gold flex items-center gap-2">
          <AlertCircle className="w-4 h-4 flex-shrink-0" />
          <span>
            {typoSuggestion}
            {onTypoFix && (
              <button
                type="button"
                onClick={onTypoFix}
                className="ml-2 underline hover:text-white"
              >
                Fix it
              </button>
            )}
          </span>
        </div>
      )}

      {/* Help text */}
      {helpText && !showError && !typoSuggestion && (
        <p id={`${name}-help`} className="text-xs text-white/60">
          {helpText}
        </p>
      )}

      {/* Checking message */}
      {checking && (
        <p className="text-xs text-white/60">
          Checking availability...
        </p>
      )}

      {/* Available message */}
      {available && !checking && !showError && touched && (
        <p className="text-xs text-green-500">
          Available
        </p>
      )}
    </div>
  );
};
