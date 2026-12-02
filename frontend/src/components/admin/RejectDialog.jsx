import { useState } from 'react';
import { X, AlertTriangle } from 'lucide-react';

export const RejectDialog = ({ hospitalName, onConfirm, onCancel, loading }) => {
  const [reason, setReason] = useState('');

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4">
      <div className="glass p-8 rounded-4xl max-w-lg w-full" onClick={(e) => e.stopPropagation()}>
        <div className="flex items-center justify-between mb-6">
          <div className="flex items-center gap-3">
            <AlertTriangle className="w-6 h-6 text-crimson" />
            <h3 className="text-2xl font-bold">Reject Hospital</h3>
          </div>
          <button onClick={onCancel} className="text-white/60 hover:text-white">
            <X className="w-6 h-6" />
          </button>
        </div>

        <p className="text-white/80 mb-4">
          You are about to reject <strong>{hospitalName}</strong>.
        </p>

        <div className="mb-6">
          <label className="block text-sm mb-2">Reason for rejection *</label>
          <textarea
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Please provide a clear reason..."
            maxLength={500}
            rows={4}
            className="w-full glass px-4 py-3 rounded-2xl resize-none"
            autoFocus
          />
          <p className="text-xs text-white/60 mt-1">{reason.length}/500 characters</p>
        </div>

        <div className="flex gap-3">
          <button onClick={onCancel} disabled={loading} className="btn-secondary flex-1">
            Cancel
          </button>
          <button
            onClick={() => onConfirm(reason)}
            disabled={loading || !reason.trim()}
            className="btn-primary flex-1 bg-crimson hover:bg-crimson/80"
          >
            {loading ? 'Rejecting...' : 'Reject Hospital'}
          </button>
        </div>
      </div>
    </div>
  );
};