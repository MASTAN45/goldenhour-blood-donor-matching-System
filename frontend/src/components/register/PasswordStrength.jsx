export const PasswordStrength = ({ strength }) => {
  const colors = {
    weak: 'bg-crimson',
    medium: 'bg-gold',
    strong: 'bg-teal'
  };

  const widths = {
    weak: 'w-1/3',
    medium: 'w-2/3',
    strong: 'w-full'
  };

  const labels = {
    weak: 'Weak - missing required rules',
    medium: 'Medium - meets requirements',
    strong: 'Strong - 12+ characters'
  };

  return (
    <div className="mt-2" aria-live="polite">
      <div className="h-1 bg-white/20 rounded-full overflow-hidden">
        <div
          className={`h-full transition-all ${colors[strength]} ${widths[strength]}`}
          role="progressbar"
          aria-valuenow={strength === 'weak' ? 33 : strength === 'medium' ? 66 : 100}
          aria-valuemin="0"
          aria-valuemax="100"
        />
      </div>
      <p className="text-xs mt-1 text-white/80">{labels[strength]}</p>
    </div>
  );
};