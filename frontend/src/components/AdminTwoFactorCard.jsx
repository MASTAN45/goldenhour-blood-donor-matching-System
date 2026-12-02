import { useCallback, useEffect, useState } from 'react';
import { ShieldCheck, KeyRound, Copy, Check, AlertCircle, RefreshCw } from 'lucide-react';
import { admin } from '../lib/api';
import { useToast } from './Toast';
import { AdminStepUpModal } from './AdminStepUpModal';

const formatBase32Secret = (secret = '') => secret.replace(/(.{4})/g, '$1 ').trim();

export const AdminTwoFactorCard = () => {
  const showToast = useToast();
  const [status, setStatus] = useState({ enabled: false, verifiedAt: null, remainingRecoveryCodes: 0 });
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [setupData, setSetupData] = useState(null);
  const [confirmCode, setConfirmCode] = useState('');
  const [recoveryCodes, setRecoveryCodes] = useState(null);
  const [copiedSecret, setCopiedSecret] = useState(false);
  const [copiedCodes, setCopiedCodes] = useState(false);
  const [manageMode, setManageMode] = useState('none'); // 'none' | 'regenerate' | 'disable'
  const [manageCode, setManageCode] = useState('');
  const [disableUsingRecovery, setDisableUsingRecovery] = useState(false);
  const [error, setError] = useState(null);
  const [stepUpOpen, setStepUpOpen] = useState(false);
  const [pendingAction, setPendingAction] = useState(null);

  const loadStatus = useCallback(async () => {
    try {
      setLoading(true);
      const res = await admin.get2faStatus();
      setStatus({
        enabled: Boolean(res?.enabled),
        verifiedAt: res?.verifiedAt || null,
        remainingRecoveryCodes: Number(res?.remainingRecoveryCodes ?? 0),
      });
    } catch {
      // Leave default disabled display if status fetch fails transiently
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadStatus();
  }, [loadStatus]);

  const isStepUpError = (err) =>
    err?.status === 403 && (err?.code === 'STEP_UP_REQUIRED' || String(err?.message || '').includes('STEP_UP_REQUIRED'));

  const runWithStepUp = async (fn) => {
    setError(null);
    setBusy(true);
    try {
      await fn();
    } catch (err) {
      if (isStepUpError(err)) {
        setPendingAction(() => fn);
        setStepUpOpen(true);
      } else {
        setError(err?.message || 'Two-factor operation failed');
      }
    } finally {
      setBusy(false);
    }
  };

  const handleStartSetup = () =>
    runWithStepUp(async () => {
      const payload = await admin.begin2faSetup();
      setSetupData(payload);
      setConfirmCode('');
      setRecoveryCodes(null);
    });

  const handleConfirmSetup = async (e) => {
    e.preventDefault();
    setError(null);
    setBusy(true);
    try {
      const res = await admin.confirm2faSetup(confirmCode.trim());
      setRecoveryCodes(res?.recoveryCodes || []);
      setSetupData(null);
      setConfirmCode('');
      setStatus({ enabled: true, verifiedAt: new Date().toISOString(), remainingRecoveryCodes: (res?.recoveryCodes || []).length });
      showToast('Two-factor authentication enabled', 'success');
    } catch (err) {
      setError(err?.message || 'Invalid authenticator code');
    } finally {
      setBusy(false);
    }
  };

  const handleManageSubmit = (e) => {
    e.preventDefault();
    const trimmed = manageCode.trim();
    if (!trimmed) return;

    if (manageMode === 'regenerate') {
      runWithStepUp(async () => {
        const res = await admin.regenerateRecoveryCodes(trimmed);
        setRecoveryCodes(res?.recoveryCodes || []);
        setStatus((prev) => ({ ...prev, remainingRecoveryCodes: (res?.recoveryCodes || []).length }));
        setManageMode('none');
        setManageCode('');
        showToast('New single-use recovery codes generated', 'success');
      });
    } else if (manageMode === 'disable') {
      runWithStepUp(async () => {
        const payload = disableUsingRecovery ? { recoveryCode: trimmed } : { totpCode: trimmed };
        await admin.disable2fa(payload);
        setStatus({ enabled: false, verifiedAt: null, remainingRecoveryCodes: 0 });
        setRecoveryCodes(null);
        setManageMode('none');
        setManageCode('');
        showToast('Two-factor authentication disabled', 'success');
      });
    }
  };

  const handleCopy = async (text, setter) => {
    try {
      await navigator.clipboard.writeText(text);
      setter(true);
      setTimeout(() => setter(false), 2000);
    } catch {
      showToast('Copy unavailable in this browser context', 'error');
    }
  };

  return (
    <div className="glass rounded-3xl p-6 border border-white/10 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3 pb-3 border-b border-white/10">
        <div className="flex items-center gap-2.5">
          <KeyRound className="w-5 h-5 text-gold flex-shrink-0" />
          <div>
            <h2 className="text-base font-semibold text-white">Two-Factor Authentication (TOTP)</h2>
            <p className="text-xs text-white/60">
              Protect admin sign-in with an RFC 6238 authenticator app and single-use recovery codes.
            </p>
          </div>
        </div>
        {!loading && (
          <span
            className={`text-xs px-2.5 py-1 rounded-full font-semibold ${
              status.enabled
                ? 'bg-teal/20 text-teal border border-teal/30'
                : 'bg-amber-500/20 text-amber-300 border border-amber-500/30'
            }`}
          >
            {status.enabled ? 'Enabled' : 'Not Enabled'}
          </span>
        )}
      </div>

      {error && (
        <div className="p-3 rounded-xl bg-crimson/10 border border-crimson/30 flex items-center gap-2 text-xs text-crimson">
          <AlertCircle className="w-4 h-4 flex-shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {!loading && !status.enabled && !setupData && (
        <div className="space-y-4">
          <p className="text-xs text-white/70">
            Admin accounts should enable an authenticator app (Google Authenticator, Aegis, 1Password, or Authy).
            Every login will require your password plus a rotating 6-digit code.
          </p>
          <button
            type="button"
            onClick={handleStartSetup}
            disabled={busy || loading}
            className="btn-primary text-xs px-5 py-2.5 rounded-xl flex items-center gap-2"
          >
            <ShieldCheck className="w-4 h-4" />
            {busy ? 'Preparing secret...' : 'Enable Two-Factor Auth'}
          </button>
        </div>
      )}

      {setupData && (
        <div className="space-y-4">
          <div className="p-4 rounded-2xl bg-white/5 border border-white/10 space-y-3">
            <p className="text-xs font-semibold text-white">1. Add this key to your authenticator app</p>
            <div className="flex flex-wrap items-center justify-between gap-2 bg-black/30 px-3 py-2.5 rounded-xl border border-white/10">
              <code className="text-xs font-mono text-gold break-all">
                {formatBase32Secret(setupData.secret)}
              </code>
              <button
                type="button"
                onClick={() => handleCopy(setupData.secret, setCopiedSecret)}
                className="btn-secondary text-xs px-3 py-1.5 rounded-lg flex items-center gap-1.5"
              >
                {copiedSecret ? <Check className="w-3.5 h-3.5 text-teal" /> : <Copy className="w-3.5 h-3.5" />}
                {copiedSecret ? 'Copied' : 'Copy Key'}
              </button>
            </div>
            <div className="text-xs text-white/60 flex flex-wrap items-center gap-3">
              <span>Account: <strong className="text-white">{setupData.account}</strong></span>
              <span>Type: Time-based (30s, 6 digits)</span>
              <a
                href={setupData.otpauthUri}
                className="text-gold underline hover:text-white"
              >
                Open Authenticator Link
              </a>
            </div>
          </div>

          <form onSubmit={handleConfirmSetup} className="space-y-3">
            <label htmlFor="totp-confirm-code" className="block text-xs text-white/70">
              2. Enter the 6-digit code from your app to activate 2FA
            </label>
            <div className="flex flex-wrap gap-3">
              <input
                id="totp-confirm-code"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={12}
                value={confirmCode}
                onChange={(e) => setConfirmCode(e.target.value)}
                placeholder="123456"
                className="input-primary px-4 py-2.5 rounded-xl text-sm font-mono tracking-widest w-44"
                required
              />
              <button
                type="submit"
                disabled={busy || confirmCode.trim().length < 6}
                className="btn-primary text-xs px-5 py-2.5 rounded-xl"
              >
                {busy ? 'Verifying...' : 'Verify & Activate 2FA'}
              </button>
              <button
                type="button"
                onClick={() => setSetupData(null)}
                disabled={busy}
                className="btn-secondary text-xs px-4 py-2.5 rounded-xl"
              >
                Cancel
              </button>
            </div>
          </form>
        </div>
      )}

      {recoveryCodes && recoveryCodes.length > 0 && (
        <div className="p-4 rounded-2xl bg-amber-500/10 border border-amber-400/30 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <p className="text-sm font-bold text-amber-200">Save Your 10 Single-Use Recovery Codes</p>
              <p className="text-xs text-amber-100/75">
                Store these offline in a password manager. They are shown only once and each works a single time.
              </p>
            </div>
            <button
              type="button"
              onClick={() => handleCopy(recoveryCodes.join('\n'), setCopiedCodes)}
              className="btn-secondary text-xs px-3 py-1.5 rounded-lg flex items-center gap-1.5"
            >
              {copiedCodes ? <Check className="w-3.5 h-3.5 text-teal" /> : <Copy className="w-3.5 h-3.5" />}
              {copiedCodes ? 'Copied All' : 'Copy All Codes'}
            </button>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-5 gap-2">
            {recoveryCodes.map((c) => (
              <code
                key={c}
                className="px-2.5 py-1.5 rounded-lg bg-black/40 border border-white/10 text-xs font-mono text-white text-center"
              >
                {c}
              </code>
            ))}
          </div>
          <div className="flex justify-end">
            <button
              type="button"
              onClick={() => setRecoveryCodes(null)}
              className="text-xs text-white/70 hover:text-white underline"
            >
              I have saved these codes
            </button>
          </div>
        </div>
      )}

      {status.enabled && manageMode === 'none' && (
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="text-xs text-white/70 space-y-1">
            <p>
              Remaining single-use recovery codes:{' '}
              <strong className="text-white">{status.remainingRecoveryCodes}</strong>
            </p>
            {status.verifiedAt && (
              <p className="text-white/50">
                Activated: {new Date(status.verifiedAt).toLocaleDateString()}
              </p>
            )}
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => {
                setManageMode('regenerate');
                setManageCode('');
                setError(null);
              }}
              className="btn-secondary text-xs px-3.5 py-2 rounded-xl flex items-center gap-1.5"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              Regenerate Recovery Codes
            </button>
            <button
              type="button"
              onClick={() => {
                setManageMode('disable');
                setManageCode('');
                setDisableUsingRecovery(false);
                setError(null);
              }}
              className="btn-secondary text-xs px-3.5 py-2 rounded-xl text-crimson border-crimson/30"
            >
              Disable 2FA
            </button>
          </div>
        </div>
      )}

      {status.enabled && manageMode !== 'none' && (
        <form onSubmit={handleManageSubmit} className="p-4 rounded-2xl bg-white/5 border border-white/10 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs font-semibold text-white">
              {manageMode === 'regenerate'
                ? 'Confirm with your current 6-digit authenticator code to generate 10 new recovery codes'
                : 'Confirm with an authenticator code or recovery code to disable 2FA'}
            </p>
            {manageMode === 'disable' && (
              <button
                type="button"
                onClick={() => {
                  setDisableUsingRecovery((v) => !v);
                  setManageCode('');
                }}
                className="text-xs text-gold underline"
              >
                {disableUsingRecovery ? 'Use 6-digit code instead' : 'Use recovery code instead'}
              </button>
            )}
          </div>
          <div className="flex flex-wrap gap-2">
            <input
              type="text"
              value={manageCode}
              onChange={(e) => setManageCode(e.target.value)}
              placeholder={disableUsingRecovery && manageMode === 'disable' ? 'XXXX-XXXX' : '123456'}
              className="input-primary px-3.5 py-2 rounded-xl text-sm font-mono w-48"
              required
            />
            <button type="submit" disabled={busy} className="btn-primary text-xs px-4 py-2 rounded-xl">
              {busy ? 'Processing...' : manageMode === 'regenerate' ? 'Regenerate Codes' : 'Confirm Disable'}
            </button>
            <button
              type="button"
              onClick={() => {
                setManageMode('none');
                setManageCode('');
              }}
              className="btn-secondary text-xs px-4 py-2 rounded-xl"
            >
              Cancel
            </button>
          </div>
        </form>
      )}

      <AdminStepUpModal
        open={stepUpOpen}
        title="Confirm Admin Password"
        description="Re-enter your admin password before managing two-factor authentication."
        onClose={() => {
          setStepUpOpen(false);
          setPendingAction(null);
        }}
        onConfirmed={() => {
          setStepUpOpen(false);
          const fn = pendingAction;
          setPendingAction(null);
          if (fn) {
            runWithStepUp(fn);
          }
        }}
      />
    </div>
  );
};
