/**
 * Forgot Password page with A0 gating.
 */

import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Mail, AlertCircle, CheckCircle } from 'lucide-react';
import { AuroraBackground } from '../components/AuroraBackground';
import { validateEmail } from '../lib/formValidation';
import { auth } from '../lib/api';

export const ForgotPassword = () => {
  const [email, setEmail] = useState('');
  const [touched, setTouched] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(false);

  const emailValidation = validateEmail(email, false);
  const fieldError = touched && emailValidation.error;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setTouched(true);
    setError(null);

    if (emailValidation.error) {
      setError('Please enter a valid email address');
      return;
    }

    setLoading(true);
    try {
      await auth.forgotPassword(email.trim().toLowerCase());
      setSuccess(true);
    } catch (err) {
      if (err.status === 429) {
        setError('Too many requests. Please wait and try again.');
      } else if (err.status === 0) {
        setError('Network error. Check your connection and try again.');
      } else {
        // Don't reveal if email exists or not for security
        setSuccess(true);
      }
    } finally {
      setLoading(false);
    }
  };

  if (success) {
    return (
      <div className="min-h-screen flex items-center justify-center p-4">
        <AuroraBackground />
        <div className="max-w-md w-full glass p-8 rounded-4xl text-center">
          <CheckCircle className="w-16 h-16 text-green-500 mx-auto mb-4" />
          <h2 className="text-2xl font-bold mb-4">Check Your Email</h2>
          <p className="text-white/80 mb-6">
            If an account exists for {email || 'that email'}, we've sent password reset instructions. The link is valid for 30 minutes.
          </p>
          <Link to="/login" className="btn-primary inline-block">
            Back to Sign In
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex items-center justify-center p-4">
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
            <Mail className="w-8 h-8 text-gold" />
            <h2 className="text-2xl font-bold">Reset Password</h2>
          </div>

          <p className="text-white/80 text-sm mb-6">
            Enter your email address and we will send you a link to reset your password.
          </p>

          {error && (
            <div className="mb-4 p-4 rounded-2xl bg-crimson/10 border border-crimson/30 flex items-start gap-3">
              <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
              <p className="text-sm text-crimson">{error}</p>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label htmlFor="email" className="block text-sm mb-2">
                Email Address<span className="text-crimson ml-1">*</span>
              </label>
              <input
                id="email"
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                onBlur={() => setTouched(true)}
                className={`w-full glass px-4 py-3 rounded-2xl ${
                  fieldError ? 'border border-crimson/50' : ''
                }`}
                placeholder="name@example.com"
                disabled={loading}
                required
                aria-required="true"
                aria-invalid={!!fieldError}
                autoFocus
              />
              {fieldError && (
                <p className="text-xs text-crimson mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3 h-3" />
                  {fieldError}
                </p>
              )}
            </div>

            <button
              type="submit"
              className="w-full btn-primary"
              disabled={loading || (touched && !!emailValidation.error)}
            >
              {loading ? 'Sending...' : 'Send Reset Link'}
            </button>
          </form>

          <div className="mt-6 text-center text-sm text-white/60">
            Remember your password?{' '}
            <Link to="/login" className="text-gold hover:text-gold/80">
              Sign in
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};
