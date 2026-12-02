import { useState, useEffect } from 'react';
import { useAuth } from '../../context/AuthContext';
import { ShieldCheck, Lock, Check, Clock, UserCheck, ShieldAlert } from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { AdminTwoFactorCard } from '../../components/AdminTwoFactorCard';
export const AdminProfile = () => {
  const { user } = useAuth();
  const showToast = useToast();

  const [profile, setProfile] = useState(null);
  const [adminLogs, setAdminLogs] = useState([]);
  const [loading, setLoading] = useState(true);

  // Change password form
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [savingPassword, setSavingPassword] = useState(false);

  useEffect(() => {
    const loadProfileAndLogs = async () => {
      setLoading(true);
      try {
        const [prof, logs] = await Promise.all([
          admin.getProfile().catch(() => null),
          admin.getAuditLogs().catch(() => [])
        ]);
        setProfile(prof);
        const myLogs = Array.isArray(logs)
          ? logs.filter(l => l.actorEmail === user?.email).slice(0, 5)
          : [];
        setAdminLogs(myLogs);
      } catch (err) {
        // silent fallback
      } finally {
        setLoading(false);
      }
    };
    loadProfileAndLogs();
  }, [user]);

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

    setSavingPassword(true);
    try {
      await admin.changePassword(currentPassword, newPassword);
      showToast('Administrator password updated successfully', 'success');
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err) {
      showToast(err.message || 'Failed to change password. Verify your current password.', 'error');
    } finally {
      setSavingPassword(false);
    }
  };

  const email = profile?.email || user?.email || 'admin@lifelink.test';
  const lastLogin = profile?.lastLoginAt
    ? new Date(profile.lastLoginAt).toLocaleString()
    : 'Active Session';

  return (
    <div className="p-4 md:p-6 max-w-3xl mx-auto space-y-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight text-white">Administrator Profile</h1>
        <p className="text-sm text-white/60 mt-1">
          System administrator credentials, active session info, and security controls.
        </p>
      </div>

      {/* Account Info Card */}
      <div className="glass rounded-3xl p-6 border border-white/10 space-y-6">
        <div className="flex items-center gap-4">
          <div className="w-14 h-14 rounded-2xl bg-gold/20 border border-gold/30 flex items-center justify-center text-gold flex-shrink-0">
            <ShieldCheck className="w-7 h-7" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-xl font-bold text-white">System Administrator</h2>
              <span className="text-xs bg-gold/20 text-gold px-2.5 py-0.5 rounded-full font-semibold">
                Super Admin
              </span>
            </div>
            <p className="text-xs text-white/60 mt-0.5">
              Full administrative privileges across GoldenHour blood network.
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-4 border-t border-white/10 text-xs">
          <div>
            <span className="text-white/40 uppercase tracking-wider block mb-1">Admin Email Address</span>
            <span className="font-medium text-white text-sm">{email}</span>
          </div>
          <div>
            <span className="text-white/40 uppercase tracking-wider block mb-1">Security Role</span>
            <span className="font-mono text-white text-sm">ROLE_ADMIN</span>
          </div>
          <div>
            <span className="text-white/40 uppercase tracking-wider block mb-1">Last Sign-in</span>
            <span className="font-medium text-white flex items-center gap-1.5">
              <Clock className="w-3.5 h-3.5 text-gold" />
              {lastLogin}
            </span>
          </div>
          <div>
            <span className="text-white/40 uppercase tracking-wider block mb-1">Account Status</span>
            <span className="text-teal font-medium flex items-center gap-1.5">
              <UserCheck className="w-3.5 h-3.5" />
              Active &amp; Authenticated
            </span>
          </div>
        </div>
      </div>

      {/* Change Password Card */}
      <div className="glass rounded-3xl p-6 border border-white/10 space-y-5">
        <div className="flex items-center gap-2 pb-3 border-b border-white/10">
          <Lock className="w-5 h-5 text-gold" />
          <h2 className="text-base font-semibold text-white">Change Administrator Password</h2>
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
            <label className="text-xs text-white/60 block mb-1.5">New Password (minimum 8 characters)</label>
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
              disabled={savingPassword}
              className="btn-primary flex items-center gap-2 px-6 py-2.5 rounded-2xl text-sm font-semibold"
            >
              {savingPassword ? (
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

      {/* Recent Actions by this Admin */}
      {adminLogs.length > 0 && (
        <div className="glass rounded-3xl p-6 border border-white/10 space-y-4">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-5 h-5 text-teal" />
            <h2 className="text-base font-semibold text-white">Your Recent Administrative Actions</h2>
          </div>
          <div className="divide-y divide-white/5 text-xs">
            {adminLogs.map(l => (
              <div key={l.id} className="py-2.5 flex items-center justify-between">
                <div>
                  <span className="font-semibold text-white">{l.action}</span>
                  <span className="text-white/50 ml-2">{l.entity} #{l.entityId}</span>
                </div>
                <span className="text-white/40">
                  {l.createdAt ? new Date(l.createdAt).toLocaleDateString() : '—'}
                </span>
              </div>
            ))}
          </div>
        </div>
      )}

      <footer className="pt-4 border-t border-white/10">
      </footer>
    </div>
  );
};
