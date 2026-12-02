import { useState, useEffect } from 'react';
import { Lock, Download, Trash2, AlertTriangle, Mail, CheckCircle } from 'lucide-react';
import { donor, apiClient } from '../../../lib/api';
import { useToast } from '../../Toast';
import { useAuth } from '../../../context/AuthContext';
import { useNavigate } from 'react-router-dom';

export const AccountSection = () => {
  const [showPasswordChange, setShowPasswordChange] = useState(false);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [passwords, setPasswords] = useState({ current: '', new: '', confirm: '' });
  const [deleteConfirmText, setDeleteConfirmText] = useState('');
  const [emailVerified, setEmailVerified] = useState(null);   // null = loading
  const [verifyStatus, setVerifyStatus] = useState(null);     // 'sent' | 'rate-limited' | 'error'
  const [sendingVerify, setSendingVerify] = useState(false);
  const toast = useToast();
  const { logout } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    donor.getProfile()
      .then((p) => setEmailVerified(p.emailVerified))
      .catch(() => setEmailVerified(undefined)); // skip if profile fails
  }, []);

  const handleSendVerification = async () => {
    setSendingVerify(true);
    setVerifyStatus(null);
    try {
      await apiClient('/auth/email/send-verification', { method: 'POST' });
      setVerifyStatus('sent');
    } catch (err) {
      if (err?.status === 429) setVerifyStatus('rate-limited');
      else if (err?.status === 400) setEmailVerified(true); // already verified
      else setVerifyStatus('error');
    } finally {
      setSendingVerify(false);
    }
  };


  const handlePasswordChange = async () => {
    if (passwords.new !== passwords.confirm) {
      toast('Passwords do not match', 'error');
      return;
    }
    if (passwords.new.length < 8) {
      toast('Password must be at least 8 characters', 'error');
      return;
    }
    try {
      await donor.changePassword(passwords.current, passwords.new);
      toast('Password changed successfully', 'success');
      setShowPasswordChange(false);
      setPasswords({ current: '', new: '', confirm: '' });
    } catch (err) {
      toast(err.message || 'Password change failed', 'error');
    }
  };

  const handleDownloadData = async () => {
    try {
      const data = await donor.exportData();
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `my-data-${new Date().toISOString().split('T')[0]}.json`;
      a.click();
      URL.revokeObjectURL(url);
      toast('Data downloaded', 'success');
    } catch (err) {
      toast('Download failed', 'error');
    }
  };

  const handleDeleteAccount = async () => {
    if (deleteConfirmText !== 'DELETE') {
      toast('Type DELETE to confirm', 'error');
      return;
    }
    try {
      await donor.deleteAccount();
      toast('Account deleted', 'success');
      logout();
      navigate('/');
    } catch (err) {
      toast('Deletion failed', 'error');
    }
  };

  return (
    <div className="space-y-4">
      {/* Email verification */}
      {emailVerified !== undefined && (
        <div className="glass p-6 rounded-2xl">
          <div className="flex items-center gap-2 mb-4">
            <Mail className="w-5 h-5 text-gold" />
            <h3 className="font-bold">Email address</h3>
          </div>
          {emailVerified ? (
            <div className="flex items-center gap-2 text-sm">
              <CheckCircle className="w-4 h-4 text-green-400 flex-shrink-0" />
              <span className="text-white/80">Your email address is verified.</span>
            </div>
          ) : (
            <div className="space-y-3">
              <div className="flex items-center gap-2">
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-gold/15 text-gold text-xs font-medium">
                  Not verified
                </span>
                <span className="text-sm text-white/70">
                  Verify your email to receive urgent request alerts.
                </span>
              </div>
              {verifyStatus === 'sent' && (
                <p className="text-sm text-white/80">
                  Verification email sent. Check your inbox and follow the link within 24 hours.
                </p>
              )}
              {verifyStatus === 'rate-limited' && (
                <p className="text-sm text-white/70">
                  Too many attempts. Please wait before requesting another verification email.
                </p>
              )}
              {verifyStatus === 'error' && (
                <p className="text-sm text-crimson">
                  Could not send verification email. Please try again later.
                </p>
              )}
              {verifyStatus !== 'sent' && (
                <button
                  onClick={handleSendVerification}
                  disabled={sendingVerify}
                  className="btn-secondary disabled:opacity-50"
                >
                  {sendingVerify ? 'Sending…' : 'Send verification email'}
                </button>
              )}
            </div>
          )}
        </div>
      )}

      {/* Change Password */}

      <div className="glass p-6 rounded-2xl">
        <div className="flex items-center gap-2 mb-4">
          <Lock className="w-5 h-5 text-gold" />
          <h3 className="font-bold">Change Password</h3>
        </div>
        {!showPasswordChange ? (
          <button onClick={() => setShowPasswordChange(true)} className="btn-secondary">
            Change Password
          </button>
        ) : (
          <div className="space-y-3">
            <input
              type="password"
              placeholder="Current password"
              value={passwords.current}
              onChange={(e) => setPasswords({ ...passwords, current: e.target.value })}
              className="w-full glass px-4 py-2 rounded-xl"
            />
            <input
              type="password"
              placeholder="New password"
              value={passwords.new}
              onChange={(e) => setPasswords({ ...passwords, new: e.target.value })}
              className="w-full glass px-4 py-2 rounded-xl"
            />
            <input
              type="password"
              placeholder="Confirm new password"
              value={passwords.confirm}
              onChange={(e) => setPasswords({ ...passwords, confirm: e.target.value })}
              className="w-full glass px-4 py-2 rounded-xl"
            />
            <div className="flex gap-2">
              <button onClick={handlePasswordChange} className="flex-1 btn-primary">
                Save
              </button>
              <button onClick={() => setShowPasswordChange(false)} className="flex-1 btn-secondary">
                Cancel
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Download Data */}
      <div className="glass p-6 rounded-2xl">
        <div className="flex items-center gap-2 mb-2">
          <Download className="w-5 h-5 text-gold" />
          <h3 className="font-bold">Download My Data</h3>
        </div>
        <p className="text-sm text-white/80 mb-4">
          Download a copy of all your data in JSON format
        </p>
        <button onClick={handleDownloadData} className="btn-secondary">
          Download Data
        </button>
      </div>

      {/* Delete Account */}
      <div className="glass p-6 rounded-2xl border border-crimson/30">
        <div className="flex items-center gap-2 mb-2">
          <Trash2 className="w-5 h-5 text-crimson" />
          <h3 className="font-bold text-crimson">Delete Account</h3>
        </div>
        <p className="text-sm text-white/80 mb-4">
          Permanently delete your account and all associated data. This action cannot be undone.
        </p>
        {!showDeleteConfirm ? (
          <button onClick={() => setShowDeleteConfirm(true)} className="btn-secondary border-crimson/50 text-crimson hover:bg-crimson/10">
            Delete My Account
          </button>
        ) : (
          <div className="space-y-3">
            <div className="flex items-start gap-3 p-3 rounded-xl bg-crimson/10">
              <AlertTriangle className="w-5 h-5 text-crimson flex-shrink-0" />
              <p className="text-sm text-crimson">
                This will permanently delete your account. Type DELETE to confirm.
              </p>
            </div>
            <input
              type="text"
              placeholder="Type DELETE"
              value={deleteConfirmText}
              onChange={(e) => setDeleteConfirmText(e.target.value)}
              className="w-full glass px-4 py-2 rounded-xl"
            />
            <div className="flex gap-2">
              <button
                onClick={handleDeleteAccount}
                disabled={deleteConfirmText !== 'DELETE'}
                className="flex-1 bg-crimson hover:bg-crimson/80 disabled:opacity-50 px-4 py-2 rounded-xl font-medium"
              >
                Delete Forever
              </button>
              <button onClick={() => setShowDeleteConfirm(false)} className="flex-1 btn-secondary">
                Cancel
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
