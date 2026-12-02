/**
 * GenderSegment – themed segmented control for gender selection.
 * WCAG: role="radiogroup", keyboard navigable, clear selected state in both themes.
 * Values match backend Gender enum: MALE, FEMALE, OTHER, PREFER_NOT_TO_SAY
 */

const OPTIONS = [
  { value: 'MALE', label: 'Male' },
  { value: 'FEMALE', label: 'Female' },
  { value: 'OTHER', label: 'Other' },
  { value: 'PREFER_NOT_TO_SAY', label: 'Prefer not to say' }
];

/**
 * @param {string}   value     - current selected value (MALE|FEMALE|OTHER|PREFER_NOT_TO_SAY)
 * @param {function} onChange  - called with new value string
 * @param {string}   id        - optional id for the group
 * @param {string}   label     - accessible label (rendered as sr-only if provided externally via <label>)
 * @param {boolean}  disabled
 * @param {string}   error
 */
export const GenderSegment = ({
  value,
  onChange,
  id = 'gender-segment',
  disabled = false,
  error
}) => {
  const handleKeyDown = (e, optValue) => {
    const idx = OPTIONS.findIndex(o => o.value === optValue);
    if (e.key === 'ArrowRight' || e.key === 'ArrowDown') {
      e.preventDefault();
      const next = OPTIONS[(idx + 1) % OPTIONS.length];
      onChange(next.value);
      document.getElementById(`${id}-${next.value}`)?.focus();
    } else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') {
      e.preventDefault();
      const prev = OPTIONS[(idx - 1 + OPTIONS.length) % OPTIONS.length];
      onChange(prev.value);
      document.getElementById(`${id}-${prev.value}`)?.focus();
    }
  };

  return (
    <div>
      <div
        role="radiogroup"
        aria-label="Gender"
        className={`flex flex-wrap gap-2 ${disabled ? 'opacity-50 pointer-events-none' : ''}`}
      >
        {OPTIONS.map(opt => {
          const selected = value === opt.value;
          return (
            <button
              key={opt.value}
              id={`${id}-${opt.value}`}
              type="button"
              role="radio"
              aria-checked={selected}
              tabIndex={selected || (!value && opt.value === 'MALE') ? 0 : -1}
              disabled={disabled}
              onClick={() => onChange(opt.value)}
              onKeyDown={e => handleKeyDown(e, opt.value)}
              className={`
                px-4 py-2 rounded-2xl text-sm font-medium transition-all
                focus:outline-none focus:ring-2 focus:ring-gold focus:ring-offset-1 focus:ring-offset-transparent
                ${selected
                  ? 'bg-gold text-midnight shadow-sm'
                  : 'glass text-inherit hover:bg-white/10 dark:hover:bg-white/10'}
              `}
            >
              {opt.label}
            </button>
          );
        })}
      </div>
      {error && (
        <p className="text-xs text-crimson mt-1">{error}</p>
      )}
    </div>
  );
};
