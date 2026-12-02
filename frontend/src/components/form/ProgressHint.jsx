/**
 * Progress hint component showing completion status.
 * Implements PROMPT 3 A0: shows "4 of 6 required fields done" beside button.
 */

export const ProgressHint = ({ completed, total, className = '' }) => {
  if (total === 0) return null;

  const percentage = Math.round((completed / total) * 100);
  const allComplete = completed === total;

  return (
    <div className={`text-xs text-white/60 flex items-center gap-2 ${className}`}>
      <div className="flex-1">
        <div className="flex justify-between mb-1">
          <span>
            {completed} of {total} required fields done
          </span>
          <span>{percentage}%</span>
        </div>
        <div className="h-1 bg-white/20 rounded-full overflow-hidden">
          <div 
            className={`h-full transition-all duration-300 ${allComplete ? 'bg-green-500' : 'bg-gold'}`}
            style={{ width: `${percentage}%` }}
          />
        </div>
      </div>
    </div>
  );
};
