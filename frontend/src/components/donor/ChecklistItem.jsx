import { MapPin, ToggleLeft, FileCheck, Calendar } from 'lucide-react';

export const ChecklistItem = ({ issue, onFix }) => {
  const getActionForIssue = (text) => {
    if (text.toLowerCase().includes('location')) {
      return { icon: MapPin, label: 'Add Location', action: 'location', color: 'teal' };
    }
    if (text.toLowerCase().includes('availability')) {
      return { icon: ToggleLeft, label: 'Turn On', action: 'availability', color: 'gold' };
    }
    if (text.toLowerCase().includes('health')) {
      return { icon: FileCheck, label: 'Declare', action: 'health', color: 'crimson' };
    }
    if (text.toLowerCase().includes('donation') || text.toLowerCase().includes('eligible')) {
      return { icon: Calendar, label: 'Set Date', action: 'lastDonation', color: 'magenta' };
    }
    return null;
  };

  const actionInfo = getActionForIssue(issue);
  if (!actionInfo) return null;

  const Icon = actionInfo.icon;

  return (
    <div className="glass p-4 rounded-2xl flex items-center justify-between gap-4">
      <div className="flex items-center gap-3 flex-1">
        <div className={`p-2 rounded-full bg-${actionInfo.color}/20`}>
          <Icon className={`w-5 h-5 text-${actionInfo.color}`} />
        </div>
        <span className="text-sm text-white/80">{issue}</span>
      </div>
      <button
        onClick={() => onFix(actionInfo.action)}
        className="btn-secondary text-sm px-4 py-2"
      >
        {actionInfo.label}
      </button>
    </div>
  );
};