/**
 * Admin Account page — /admin/account
 * Shows the signed-in admin's email and role, with Change Password security form.
 */

import { useState } from 'react';
import { useAuth } from '../../context/AuthContext';
import { ShieldCheck, Lock, Check } from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { AdminTwoFactorCard } from '../../components/AdminTwoFactorCard';

const Field = ({ label, value }) => (
  <div>
    <dt className="text-xs text-white/50 uppercase tracking-wide mb-1">{label}</dt>
    <dd className="text-sm font-medium text-white">{value || <span className="text-white/30">—</span>}</dd>
  </div>
);

export const AdminAccount = () => {
  const { user } = useAuth();
  const showToast = useToast();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [saving, setSaving] = useState(false);

  const email = user?.email || '—';

  const handleChangePassword = async (e) => {
    e.preventDefault();
    if (newPassword.length < 8) {
      showToast('New password must be at least 8 characters', 'error');
      return;
    }
    if (newPassword !== confirmPassword) {
      showToast('New passwords do not match', 'error');
      return;
    }

    try {
      setSaving(true);
      await admin.changePassword(currentPassword, newPassword);
      showToast('Password changed successfully', 'success');
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err) {
      showToast(err.message || 'Failed to change password. Please verify current password.', 'error');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="p-4 md:p-6 max-w-2xl mx-auto space-y-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Account & Security</h1>
        <p className="text-sm text-white/60 mt-1">
          Administrator credentials and security settings.
        </p>
      </div>

      {/* Account Info Card */}
      <div className="glass rounded-3xl p-6 border border-white/10">
        <div className="flex items-center gap-3 mb-6">
          <div className="w-12 h-12 rounded-2xl bg-gold/20 border border-gold/30 flex items-center justify-center text-gold flex-shrink-0">
            <ShieldCheck className="w-6 h-6" />
          </div>
          <div>
            <p className="text-lg font-bold text-white">System Administrator</p>
            <span className="text-xs bg-gold/20 text-gold px-2 py-0.5 rounded-full font-medium">
              Super Admin Privileges
            </span>
          </div>
        </div>

        <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2 border-t border-white/10">
          <Field label="Admin Email (Read-Only)" value={email} />
          <Field label="Role Permission" value="ROLE_ADMIN" />
        </dl>
      </div>

      {/* Change Password Card */}
      <div className="glass rounded-3xl p-6 border border-white/10 space-y-5">
        <div className="flex items-center gap-2 pb-3 border-b border-white/10">
          <Lock className="w-5 h-5 text-gold" />
          <h2 className="text-base font-semibold text-white">Change Admin Password</h2>
        </div>

        <form onSubmit={handleChangePassword} className="space-y-4">
          <div>
            <label className="text-xs text-white/60 block mb-1.5">Current Password</label>
            <input
              type="password"
              required
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
              placeholder="Enter current password"
            />
          </div>

          <div>
            <label className="text-xs text-white/60 block mb-1.5">New Password (min 8 chars)</label>
            <input
              type="password"
              required
              minLength={8}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
              placeholder="Enter new strong password"
            />
          </div>

          <div>
            <label className="text-xs text-white/60 block mb-1.5">Confirm New Password</label>
            <input
              type="password"
              required
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
              placeholder="Re-enter new password"
            />
          </div>

          <div className="pt-2 flex justify-end">
            <button
              type="submit"
              disabled={saving}
              className="btn-primary flex items-center gap-2 px-6 py-2.5 rounded-2xl text-sm font-semibold"
            >
              {saving ? (
                <span className="animate-spin w-4 h-4 border-2 border-midnight border-t-transparent rounded-full" />
              ) : (
                <Check className="w-4 h-4" />
              )}
              Update Password
            </button>
          </div>
        </form>
      </div>

      <AdminTwoFactorCard />
    </div>
  );
};
