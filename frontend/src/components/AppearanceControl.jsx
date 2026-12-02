import { Moon, Monitor } from 'lucide-react';
import { useState, useEffect } from 'react';

export const AppearanceControl = ({ className = '' }) => {
  const [preference, setPreference] = useState(() => {
    const stored = localStorage.getItem('themePreference') || 'dark';
    // Migrate: if stored preference is "light", switch to "dark"
    if (stored === 'light') {
      localStorage.setItem('themePreference', 'dark');
      localStorage.setItem('theme', 'dark');
      return 'dark';
    }
    return stored;
  });

  const applyTheme = (themePref) => {
    // Dark-only: "system" follows device but light resolves to dark anyway
    let effective = 'dark';
    if (themePref === 'system') {
      // System preference: we keep dark since there's no light theme
      effective = 'dark';
    }
    document.body.className = '';
    localStorage.setItem('theme', effective);
    localStorage.setItem('themePreference', themePref);
  };

  useEffect(() => {
    applyTheme(preference);
  }, [preference]);

  const selectOption = (opt) => {
    setPreference(opt);
    applyTheme(opt);
  };

  const options = [
    { id: 'dark', label: 'Dark', icon: Moon },
    { id: 'system', label: 'System', icon: Monitor },
  ];

  return (
    <div className={`flex items-center justify-between gap-2 ${className}`}>
      <span className="text-xs text-white/60 font-medium">Appearance</span>
      <div className="flex bg-white/5 border border-white/10 rounded-xl p-0.5 gap-0.5" role="radiogroup" aria-label="Appearance selection">
        {options.map((opt) => {
          const Icon = opt.icon;
          const active = preference === opt.id;
          return (
            <button
              key={opt.id}
              type="button"
              role="radio"
              aria-checked={active}
              title={opt.label}
              onClick={() => selectOption(opt.id)}
              className={`flex items-center gap-1 px-2 py-1 rounded-lg text-xs transition-all ${
                active
                  ? 'bg-white/20 text-white font-medium shadow-sm'
                  : 'text-white/50 hover:text-white/80 hover:bg-white/5'
              }`}
            >
              <Icon className="w-3.5 h-3.5" />
              <span>{opt.label}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
};
