import { useState } from 'react';
import { useNavigate, Link, useSearchParams } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Droplet, Heart, Eye, EyeOff, AlertCircle, KeyRound } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../components/Toast';
import { AuroraBackground } from '../components/AuroraBackground';
import { Footer } from '../components/Footer';
import { ApiError } from '../lib/errors';
import {
  MagneticCta,
  getShakeKeyframes,
  useReducedMotionSafe,
  usePageVisible,
  DURATIONS,
  EASINGS,
} from '../motion';

export const Login = () => {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [requiresTotp, setRequiresTotp] = useState(false);
  const [useRecoveryCode, setUseRecoveryCode] = useState(false);
  const [secondFactorCode, setSecondFactorCode] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [shakeCount, setShakeCount] = useState(0);
  const [touched, setTouched] = useState({ email: false, password: false });
  const { login } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const isSessionEnded = searchParams.get('reason') === 'session_ended';
  const reduced = useReducedMotionSafe();
  const pageVisible = usePageVisible();
  const pulseLogo = !reduced && pageVisible;

  const validateForm = () => {
    const errors = {};
    if (!email || !email.trim()) {
      errors.email = 'Enter your email address';
    } else if (!email.includes('@')) {
      errors.email = 'An email address needs an @ symbol';
    }
    if (!password || !password.trim()) {
      errors.password = 'Enter your password';
    } else if (password.length < 8) {
      errors.password = 'Password must be at least 8 characters';
    }
    return errors;
  };

  const fieldErrors = validateForm();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    setTouched({ email: true, password: true });

    const errors = validateForm();
    if (Object.keys(errors).length > 0) {
      setError('Please complete all required fields');
      setShakeCount((c) => c + 1);
      return;
    }

    setLoading(true);
    try {
      const secondFactor = requiresTotp
        ? (useRecoveryCode ? { recoveryCode: secondFactorCode.trim() } : { totpCode: secondFactorCode.trim() })
        : undefined;
      const user = await login(email.trim().toLowerCase(), password, secondFactor);
      toast('Welcome back', 'success');
      const route = user.role === 'DONOR' ? '/donor' :
                    user.role === 'REQUESTER' ? '/hospital' : '/admin';
      navigate(route);
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 403 && (err.code === 'TOTP_REQUIRED' || String(err.message || '').startsWith('TOTP_REQUIRED:'))) {
          setRequiresTotp(true);
          setSecondFactorCode('');
          setError(null);
        } else if (err.status === 401) {
          setError(
            requiresTotp
              ? 'Invalid authenticator or recovery code. Please try again.'
              : 'Wrong email or password. Please try again.'
          );
        } else if (err.status === 0) {
          setError('Network error. Check your connection and try again.');
        } else {
          setError(err.message || 'Something went wrong. Please try again.');
        }
      } else {
        setError('Something went wrong. Please try again.');
      }
      setShakeCount((c) => c + 1);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col">
      <AuroraBackground />
      <div className="flex-1 flex items-center justify-center p-4">
        <div className="w-full max-w-6xl grid lg:grid-cols-2 gap-8 items-center">
          <motion.div
            initial={reduced ? { opacity: 0 } : { opacity: 0, x: -24 }}
            animate={{ opacity: 1, x: 0 }}
            transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.base, ease: EASINGS.standard }}
            className="hidden lg:block"
          >
            <Link to="/" className="flex items-center gap-3 mb-6 hover:opacity-80 transition-opacity">
              <motion.div
                animate={pulseLogo ? { scale: [1, 1.08, 1] } : { scale: 1 }}
                transition={pulseLogo ? { duration: 2.6, repeat: Infinity, ease: 'easeInOut' } : { duration: DURATIONS.reduced }}
                className="relative"
              >
                <Droplet className="w-16 h-16 text-crimson fill-crimson" />
                <Heart className="w-8 h-8 text-white absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2" />
              </motion.div>
              <h1 className="text-5xl font-bold text-gradient">GoldenHour</h1></Link>
            <p className="text-2xl text-white/80 mb-4">Every drop counts.<br />Every second matters.</p>
            <p className="text-white/60 mb-6">Connect donors with those in need in the golden hour.</p>
            
            <div className="flex gap-4">
              <Link to="/faq" className="text-sm text-white/60 hover:text-white transition-colors underline">
                Frequently Asked Questions
              </Link>
              <Link to="/eligibility" className="text-sm text-white/60 hover:text-white transition-colors underline">
                Eligibility Criteria
              </Link>
            </div>
          </motion.div>

          <motion.div
            key={`form-shake-${shakeCount}`}
            animate={shakeCount > 0 ? getShakeKeyframes(reduced) : { x: 0 }}
            className="glass p-8 rounded-4xl"
          >
            <h2 className="text-3xl font-bold mb-6">Welcome Back</h2>
            
            {isSessionEnded && !error && (
              <div className="mb-4 p-4 rounded-2xl bg-gold/10 border border-gold/30 flex items-start gap-3">
                <AlertCircle className="w-5 h-5 text-gold flex-shrink-0 mt-0.5" />
                <p className="text-sm text-gold">Your session has ended. Please sign in again.</p>
              </div>
            )}

            {error && (
              <div className="mb-4 p-4 rounded-2xl bg-crimson/10 border border-crimson/30 flex items-start gap-3">
                <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
                <p className="text-sm text-crimson">{error}</p>
              </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label htmlFor="email" className="block text-sm mb-2">
                  Email<span className="text-crimson ml-1">*</span>
                </label>
                <input
                  id="email"
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  onBlur={() => setTouched({ ...touched, email: true })}
                  className={`w-full glass px-4 py-3 rounded-2xl focus:ring-2 ring-gold transition-colors ${
                    touched.email && fieldErrors.email ? 'border border-crimson/50' : ''
                  }`}
                  disabled={loading}
                  required
                  aria-required="true"
                  aria-invalid={touched.email && fieldErrors.email}
                />
                {touched.email && fieldErrors.email && (
                  <p className="text-xs text-crimson mt-1 flex items-center gap-1">
                    <AlertCircle className="w-3 h-3" />
                    {fieldErrors.email}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="password" className="block text-sm mb-2">
                  Password<span className="text-crimson ml-1">*</span>
                </label>
                <div className="relative">
                  <input
                    id="password"
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    onBlur={() => setTouched({ ...touched, password: true })}
                    className={`w-full glass px-4 py-3 pr-12 rounded-2xl focus:ring-2 ring-gold transition-colors ${
                      touched.password && fieldErrors.password ? 'border border-crimson/50' : ''
                    }`}
                    disabled={loading}
                    required
                    aria-required="true"
                    aria-invalid={touched.password && fieldErrors.password}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(!showPassword)}
                    className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
                    tabIndex="-1"
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                  >
                    {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                  </button>
                </div>
                {touched.password && fieldErrors.password && (
                  <p className="text-xs text-crimson mt-1 flex items-center gap-1">
                    <AlertCircle className="w-3 h-3" />
                    {fieldErrors.password}
                  </p>
                )}
              </div>

              {requiresTotp && (
                <div className="p-4 rounded-2xl bg-gold/10 border border-gold/30 space-y-3">
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 text-xs font-semibold text-gold">
                      <KeyRound className="w-4 h-4" />
                      <span>Two-Factor Verification Required</span>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        setUseRecoveryCode((v) => !v);
                        setSecondFactorCode('');
                        setError(null);
                      }}
                      className="text-xs text-white/70 hover:text-white underline"
                    >
                      {useRecoveryCode ? 'Use authenticator code' : 'Use recovery code'}
                    </button>
                  </div>
                  <div>
                    <label htmlFor="totp-login-code" className="block text-xs text-white/80 mb-1.5">
                      {useRecoveryCode ? 'Single-Use Recovery Code (XXXX-XXXX)' : '6-Digit Authenticator Code'}
                    </label>
                    <input
                      id="totp-login-code"
                      type="text"
                      value={secondFactorCode}
                      onChange={(e) => setSecondFactorCode(e.target.value)}
                      placeholder={useRecoveryCode ? 'ABCD-EFGH' : '123456'}
                      className="w-full glass px-4 py-2.5 rounded-xl text-sm font-mono tracking-widest focus:ring-2 ring-gold"
                      autoFocus
                      required
                    />
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      setRequiresTotp(false);
                      setSecondFactorCode('');
                      setError(null);
                    }}
                    className="text-xs text-white/50 hover:text-white"
                  >
                    Use another account
                  </button>
                </div>
              )}

              <MagneticCta type="submit" className="w-full btn-primary" disabled={loading}>
                {loading ? 'Signing in...' : requiresTotp ? 'Verify & Sign In' : 'Sign In'}
              </MagneticCta>

              <div className="text-center">
                <Link to="/forgot-password" className="text-sm text-white/60 hover:text-white transition-colors">
                  Forgot password?
                </Link>
              </div>
            </form>

            <div className="mt-6 text-center space-y-2">
              <Link to="/register" className="block text-sm text-white/60 hover:text-white transition-colors">
                Don't have an account? <span className="text-gold">Create one</span>
              </Link>
              <div className="flex justify-center gap-4 pt-2 lg:hidden">
                <Link to="/faq" className="text-xs text-white/60 hover:text-white transition-colors">FAQ</Link>
                <Link to="/eligibility" className="text-xs text-white/60 hover:text-white transition-colors">Eligibility</Link>
              </div>
            </div>
          </motion.div>
        </div>
      </div>
      <Footer />
    </div>
  );
};
