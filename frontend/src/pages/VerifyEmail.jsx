/**
 * Email verification page — /verify-email?token=<token>
 * Called when a donor clicks the link in their welcome email.
 * Posts the token to POST /auth/email/verify and shows result.
 */

import { useEffect, useState } from 'react';
import { useLocation, useSearchParams, Link } from 'react-router-dom';
import { Helmet } from 'react-helmet-async';
import { CheckCircle, XCircle, Loader } from 'lucide-react';
import { apiClient } from '../lib/api';

function extractVerificationToken(hash, searchParams) {
  if (hash) {
    const cleaned = hash.startsWith('#') ? hash.slice(1) : hash;
    const hp = new URLSearchParams(cleaned.startsWith('?') ? cleaned.slice(1) : cleaned);
    const ft = hp.get('token');
    if (ft) return ft;
  }
  return searchParams.get('token') || '';
}

export const VerifyEmail = () => {
  const location = useLocation();
  const [params] = useSearchParams();
  const [token] = useState(() => extractVerificationToken(location.hash || window.location.hash, params));
  const [state, setState] = useState('loading'); // loading | success | error | missing
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
    if (token && window.history?.replaceState) {
      window.history.replaceState({}, '', '/verify-email');
    }
  }, [token]);

  useEffect(() => {
    if (!token) {
      setState('missing');
      return;
    }

    apiClient('/auth/email/verify', {
      method: 'POST',
      body: JSON.stringify({ token }),
    })
      .then(() => setState('success'))
      .catch(err => {
        const msg = err.message || 'The link may have expired or already been used.';
        setErrorMessage(msg);
        setState('error');
      });
  }, [token]);

  return (
    <div className="min-h-screen flex items-center justify-center p-6 bg-midnight">
      <Helmet>
        <meta name="referrer" content="no-referrer" />
      </Helmet>
      <div className="glass rounded-3xl p-10 max-w-md w-full text-center">
        {state === 'loading' && (
          <>
            <Loader className="w-12 h-12 mx-auto mb-4 text-gold animate-spin" />
            <h1 className="text-2xl font-bold mb-2">Verifying your email</h1>
            <p className="text-white/60 text-sm">Please wait a moment.</p>
          </>
        )}

        {state === 'success' && (
          <>
            <CheckCircle className="w-14 h-14 mx-auto mb-4 text-teal" />
            <h1 className="text-2xl font-bold mb-2">Email verified</h1>
            <p className="text-white/60 text-sm mb-6">
              You will now receive blood request alerts by email when a request matches
              your blood group. You can manage alert preferences from your profile.
            </p>
            <Link to="/donor" className="btn-primary inline-block">
              Go to dashboard
            </Link>
          </>
        )}

        {state === 'error' && (
          <>
            <XCircle className="w-14 h-14 mx-auto mb-4 text-crimson" />
            <h1 className="text-2xl font-bold mb-2">Verification failed</h1>
            <p className="text-white/60 text-sm mb-2">{errorMessage}</p>
            <p className="text-white/40 text-xs mb-6">
              You can request a new verification link from your donor profile settings.
            </p>
            <Link to="/login" className="btn-secondary inline-block">
              Sign in
            </Link>
          </>
        )}

        {state === 'missing' && (
          <>
            <XCircle className="w-14 h-14 mx-auto mb-4 text-crimson" />
            <h1 className="text-2xl font-bold mb-2">Invalid link</h1>
            <p className="text-white/60 text-sm mb-6">
              No verification token found. Please use the link from your welcome email,
              or request a new one from your profile settings.
            </p>
            <Link to="/login" className="btn-secondary inline-block">
              Sign in
            </Link>
          </>
        )}
      </div>
    </div>
  );
};
