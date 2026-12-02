import { useState } from 'react';
import { Lock, AlertCircle, X } from 'lucide-react';
import { admin } from '../lib/api';

export const AdminStepUpModal = ({ open, title, description, onConfirmed, onClose }) => {
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  if (!open) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!password) return;
    setLoading(true);
    setError(null);
    try {
      await admin.stepUp(password);
      setPassword('');
      onConfirmed?.();
    } catch (err) {
      setError(err?.message || 'Password confirmation failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
      <div className="glass p-6 rounded-3xl border border-white/10 max-w-md w-full space-y-4">
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <Lock className="w-5 h-5 text-gold flex-shrink-0" />
            <div>
              <h3 className="text-lg font-bold text-white">{title || 'Confirm Admin Identity'}</h3>
              <p className="text-xs text-white/60 mt-0.5">
                {description || 'Re-enter your admin password to authorize sensitive actions for the next 10 minutes.'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="text-white/50 hover:text-white"
            aria-label="Close confirmation dialog"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {error && (
          <div className="p-3 rounded-xl bg-crimson/10 border border-crimson/30 flex items-center gap-2 text-xs text-crimson">
            <AlertCircle className="w-4 h-4 flex-shrink-0" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label htmlFor="admin-step-up-password" className="block text-xs text-white/70 mb-1.5">
              Admin Password
            </label>
            <input
              id="admin-step-up-password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter current admin password"
              className="w-full glass px-4 py-2.5 rounded-xl text-sm"
              autoFocus
              required
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              className="btn-secondary text-xs px-4 py-2 rounded-xl"
              disabled={loading}
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={loading || !password}
              className="btn-primary text-xs px-4 py-2 rounded-xl"
            >
              {loading ? 'Verifying...' : 'Confirm & Continue'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
