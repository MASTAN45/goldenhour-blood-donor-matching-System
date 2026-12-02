import { useState, useEffect, useMemo } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { Helmet } from 'react-helmet-async';
import { ArrowLeft, AlertCircle, CheckCircle, Eye, EyeOff, Shield } from 'lucide-react';
import { AuroraBackground } from '../components/AuroraBackground';
import { auth } from '../lib/api';

const RULES = [
  { id: 'length', label: 'At least 8 characters', test: (p) => p.length >= 8 && p.length <= 64 },
  { id: 'upper', label: 'One uppercase letter', test: (p) => /[A-Z]/.test(p) },
  { id: 'lower', label: 'One lowercase letter', test: (p) => /[a-z]/.test(p) },
  { id: 'number', label: 'One number', test: (p) => /\d/.test(p) },
  { id: 'special', label: 'One special character', test: (p) => /[^A-Za-z0-9]/.test(p) },
];

function extractFragmentToken(hash) {
  if (!hash) return '';
  const cleaned = hash.startsWith('#') ? hash.slice(1) : hash;
  const params = new URLSearchParams(cleaned.startsWith('?') ? cleaned.slice(1) : cleaned);
  return params.get('token') || (!cleaned.includes('=') ? cleaned : '');
}

const strengthLabel = (score) => {
  if (score <= 1) return { text: 'Weak', color: 'bg-crimson', width: '20%' };
  if (score <= 2) return { text: 'Fair', color: 'bg-orange-500', width: '40%' };
  if (score <= 3) return { text: 'Good', color: 'bg-yellow-500', width: '60%' };
  if (score <= 4) return { text: 'Strong', color: 'bg-green-500', width: '80%' };
  return { text: 'Very strong', color: 'bg-emerald-500', width: '100%' };
};

export const ResetPassword = () => {
  const location = useLocation();
  const [token] = useState(() => extractFragmentToken(location.hash || window.location.hash));

  const [validating, setValidating] = useState(true);
  const [tokenValid, setTokenValid] = useState(false);
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(false);

  // Strip fragment token from address bar immediately
  useEffect(() => {
    if (token && window.history?.replaceState) {
      window.history.replaceState({}, '', '/reset-password');
    }
  }, [token]);

  // Validate token on mount
  useEffect(() => {
    if (!token) {
      setValidating(false);
      return;
    }
    auth.validateResetToken(token)
      .then((res) => setTokenValid(res.valid === true))
      .catch(() => setTokenValid(false))
      .finally(() => setValidating(false));
  }, [token]);

  const score = useMemo(() => RULES.filter((r) => r.test(password)).length, [password]);
  const noSpaces = !/\s/.test(password);
  const strength = strengthLabel(score);
  const passwordsMatch = password === confirm && password.length > 0;
  const canSubmit = score === RULES.length && noSpaces && passwordsMatch && !loading;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!canSubmit) return;
    setError(null);
    setLoading(true);
    try {
      await auth.resetPassword(token, password);
      setSuccess(true);
    } catch (err) {
      setError(err.message || 'Failed to reset password. The link may have expired.');
    } finally {
      setLoading(false);
    }
  };

  if (validating) {
    return (
      <div className="min-h-screen flex items-center justify-center">
        <Helmet>
          <meta name="referrer" content="no-referrer" />
        </Helmet>
        <AuroraBackground />
        <div className="animate-spin w-12 h-12 border-4 border-gold border-t-transparent rounded-full" />
      </div>
    );
  }

  if (success) {
    return (
      <div className="min-h-screen flex items-center justify-center p-4">
        <Helmet>
          <meta name="referrer" content="no-referrer" />
        </Helmet>
        <AuroraBackground />
        <div className="max-w-md w-full glass p-8 rounded-4xl text-center">
          <CheckCircle className="w-16 h-16 text-green-500 mx-auto mb-4" />
          <h2 className="text-2xl font-bold mb-4">Password Reset Complete</h2>
          <p className="text-white/80 mb-6">
            Your password has been changed successfully. You can now sign in with your new password.
          </p>
          <Link to="/login" className="btn-primary inline-block">
            Sign In
          </Link>
        </div>
      </div>
    );
  }

  if (!tokenValid) {
    return (
      <div className="min-h-screen flex items-center justify-center p-4">
        <Helmet>
          <meta name="referrer" content="no-referrer" />
        </Helmet>
        <AuroraBackground />
        <div className="max-w-md w-full glass p-8 rounded-4xl text-center">
          <AlertCircle className="w-16 h-16 text-crimson mx-auto mb-4" />
          <h2 className="text-2xl font-bold mb-4">Invalid or Expired Link</h2>
          <p className="text-white/80 mb-6">
            This password reset link is invalid or has expired. Please request a new one.
          </p>
          <Link to="/forgot-password" className="btn-primary inline-block">
            Request New Link
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex items-center justify-center p-4">
      <Helmet>
        <meta name="referrer" content="no-referrer" />
      </Helmet>
      <AuroraBackground />
      <div className="max-w-md w-full">
        <div className="mb-6">
          <Link to="/login" className="flex items-center gap-2 text-white/60 hover:text-white">
            <ArrowLeft className="w-5 h-5" />
            Back to Sign In
          </Link>
        </div>

        <div className="glass p-8 rounded-4xl">
          <div className="flex items-center gap-3 mb-6">
            <Shield className="w-8 h-8 text-gold" />
            <h2 className="text-2xl font-bold">Set New Password</h2>
          </div>

          {error && (
            <div className="mb-4 p-4 rounded-2xl bg-crimson/10 border border-crimson/30 flex items-start gap-3">
              <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
              <p className="text-sm text-crimson">{error}</p>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label htmlFor="password" className="block text-sm mb-2">
                New Password<span className="text-crimson ml-1">*</span>
              </label>
              <div className="relative">
                <input
                  id="password"
                  type={showPassword ? 'text' : 'password'}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="w-full glass px-4 py-3 rounded-2xl pr-12"
                  placeholder="Enter new password"
                  disabled={loading}
                  required
                  autoFocus
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-white/40 hover:text-white"
                  tabIndex={-1}
                >
                  {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                </button>
              </div>

              {/* Strength meter */}
              {password.length > 0 && (
                <div className="mt-2">
                  <div className="h-1.5 bg-white/10 rounded-full overflow-hidden">
                    <div
                      className={`h-full ${strength.color} transition-all duration-300 rounded-full`}
                      style={{ width: strength.width }}
                    />
                  </div>
                  <p className="text-xs mt-1 text-white/60">{strength.text}</p>
                </div>
              )}

              {/* Password checklist */}
              <ul className="mt-3 space-y-1">
                {RULES.map((rule) => {
                  const passed = password.length > 0 && rule.test(password);
                  return (
                    <li key={rule.id} className="flex items-center gap-2 text-xs">
                      {passed ? (
                        <CheckCircle className="w-3.5 h-3.5 text-green-500" />
                      ) : (
                        <div className="w-3.5 h-3.5 rounded-full border border-white/30" />
                      )}
                      <span className={passed ? 'text-green-400' : 'text-white/50'}>
                        {rule.label}
                      </span>
                    </li>
                  );
                })}
              </ul>
            </div>

            <div>
              <label htmlFor="confirm" className="block text-sm mb-2">
                Confirm Password<span className="text-crimson ml-1">*</span>
              </label>
              <div className="relative">
                <input
                  id="confirm"
                  type={showConfirm ? 'text' : 'password'}
                  value={confirm}
                  onChange={(e) => setConfirm(e.target.value)}
                  className={`w-full glass px-4 py-3 rounded-2xl pr-12 ${
                    confirm.length > 0 && !passwordsMatch ? 'border border-crimson/50' : ''
                  }`}
                  placeholder="Confirm new password"
                  disabled={loading}
                  required
                />
                <button
                  type="button"
                  onClick={() => setShowConfirm(!showConfirm)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-white/40 hover:text-white"
                  tabIndex={-1}
                >
                  {showConfirm ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                </button>
              </div>
              {confirm.length > 0 && !passwordsMatch && (
                <p className="text-xs text-crimson mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3 h-3" />
                  Passwords do not match
                </p>
              )}
            </div>

            <button
              type="submit"
              className="w-full btn-primary"
              disabled={!canSubmit}
            >
              {loading ? 'Resetting...' : 'Reset Password'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};
