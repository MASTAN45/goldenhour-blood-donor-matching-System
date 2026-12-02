import { Check, X } from 'lucide-react';

export const PasswordChecklist = ({ checks }) => {
  const rules = [
    { key: 'length', label: '8-64 characters' },
    { key: 'uppercase', label: 'One uppercase letter' },
    { key: 'lowercase', label: 'One lowercase letter' },
    { key: 'number', label: 'One number' },
    { key: 'special', label: 'One special character (!@#$...)' },
    { key: 'noSpaces', label: 'No spaces' },
    { key: 'notCommon', label: 'Not a common password' },
    { key: 'notEmailPart', label: 'Does not contain your email username' }
  ];

  return (
    <div className="mt-2 space-y-1" role="list" aria-label="Password requirements">
      {rules.map(({ key, label }) => (
        <div
          key={key}
          className={`flex items-center gap-2 text-xs ${
            checks[key] ? 'text-teal' : 'text-white/60'
          }`}
          role="listitem"
        >
          {checks[key] ? (
            <Check className="w-3 h-3" aria-label="Requirement met" />
          ) : (
            <X className="w-3 h-3" aria-label="Requirement not met" />
          )}
          <span>{label}</span>
        </div>
      ))}
    </div>
  );
};