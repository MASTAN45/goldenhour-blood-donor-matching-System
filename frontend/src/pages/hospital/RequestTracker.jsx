import { useState, useEffect, useCallback } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { motion, AnimatePresence } from 'framer-motion';
import { ArrowLeft, AlertCircle, RefreshCw } from 'lucide-react';
import { requests } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { usePolling } from '../../hooks/usePolling';
import { ProgressRing } from '../../components/tracker/ProgressRing';
import { DonorRow } from '../../components/tracker/DonorRow';
import {
  BloodDropGauge,
  RequestLifecycleDiagram,
  SuccessMoment,
  getModalBackdropVariants,
  getModalLiftVariants,
  useReducedMotionSafe,
} from '../../motion';

export const RequestTracker = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const [tracker, setTracker] = useState(null);
  const [loadError, setLoadError] = useState(null);
  const [showCancel, setShowCancel] = useState(false);
  const reduced = useReducedMotionSafe();
  const backdropVars = getModalBackdropVariants(reduced);
  const liftVars = getModalLiftVariants(reduced);

  // P2 guard: if id param is literally "undefined" or missing, bail out immediately
  const idIsValid = id && id !== 'undefined';

  const loadTracker = useCallback(async () => {
    if (!idIsValid) return;
    try {
      setLoadError(null);
      const data = await requests.getTracker(id);
      setTracker(data);
    } catch (err) {
      setLoadError(err);
      // Only toast on the first load; polling failures are silent
      if (!tracker) {
        toast(err?.message || 'Failed to load request tracker', 'error');
      }
    }
  }, [id, idIsValid]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (idIsValid) loadTracker();
  }, [id, idIsValid]); // eslint-disable-line react-hooks/exhaustive-deps

  // Poll only while tracker has loaded (avoid hammering on error)
  usePolling(loadTracker, 30000, !!tracker && !loadError);

  const handleCancel = async () => {
    try {
      await requests.cancel(id);
      toast('Request cancelled', 'success');
      navigate('/hospital');
    } catch (err) {
      toast('Failed to cancel request', 'error');
    }
  };

  // --- Guard: invalid id param ---
  if (!idIsValid) {
    return (
      <div className="max-w-4xl mx-auto space-y-6">
        <Link to="/hospital/history" className="flex items-center gap-2 text-white/60 hover:text-white">
          <ArrowLeft className="w-5 h-5" />
          Back to history
        </Link>
        <div className="glass p-12 rounded-3xl text-center border border-crimson/20">
          <AlertCircle className="w-12 h-12 text-crimson mx-auto mb-4" />
          <h2 className="text-xl font-bold mb-2">Request not found</h2>
          <p className="text-white/60 mb-6">The request ID is invalid. Please return to the request history.</p>
          <Link to="/hospital/history" className="btn-primary inline-flex items-center gap-2 px-5 py-2.5 rounded-2xl text-sm">
            Go to history
          </Link>
        </div>
      </div>
    );
  }

  // --- Loading state ---
  if (!tracker && !loadError) {
    return (
      <div className="max-w-4xl mx-auto space-y-6">
        <div className="skeleton h-8 w-36 rounded-xl" />
        <div className="glass p-8 rounded-4xl space-y-6">
          <div className="skeleton h-10 w-48 rounded-xl" />
          <div className="flex items-center gap-8">
            <div className="skeleton w-28 h-28 rounded-full" />
            <div className="flex-1 space-y-3">
              <div className="skeleton h-6 w-32 rounded-xl" />
              <div className="skeleton h-8 w-20 rounded-xl" />
            </div>
          </div>
          <div className="skeleton h-6 w-40 rounded-xl" />
          {[1, 2, 3].map(i => <div key={i} className="skeleton h-16 rounded-2xl" />)}
        </div>
      </div>
    );
  }

  // --- Error state ---
  if (loadError) {
    const is404 = loadError?.status === 404;
    const is403 = loadError?.status === 403;
    return (
      <div className="max-w-4xl mx-auto space-y-6">
        <Link to="/hospital/history" className="flex items-center gap-2 text-white/60 hover:text-white">
          <ArrowLeft className="w-5 h-5" />
          Back to history
        </Link>
        <div className="glass p-12 rounded-3xl text-center border border-crimson/20">
          <AlertCircle className="w-12 h-12 text-crimson mx-auto mb-4" />
          <h2 className="text-xl font-bold mb-2">
            {is404 ? 'Request not found' : is403 ? 'Access denied' : 'Could not load tracker'}
          </h2>
          <p className="text-white/60 mb-6">
            {is404
              ? 'This request does not exist or has been deleted.'
              : is403
              ? 'You do not have permission to view this request.'
              : loadError?.message || 'An error occurred. Please try again.'}
          </p>
          <div className="flex gap-3 justify-center">
            {!is403 && !is404 && (
              <button onClick={loadTracker} className="btn-secondary flex items-center gap-2 text-sm">
                <RefreshCw className="w-4 h-4" />
                Retry
              </button>
            )}
            <Link to="/hospital/history" className="btn-primary inline-flex items-center gap-2 px-5 py-2.5 rounded-2xl text-sm">
              Go to history
            </Link>
          </div>
        </div>
      </div>
    );
  }

  // --- Success state ---
  // P2 fix: destructure with safe defaults so null/undefined responses never crashes .map()
  const { summary = {}, responses = [] } = tracker || {};
  const filled = summary.status === 'FILLED';
  const safeResponses = Array.isArray(responses) ? responses : [];

  return (
    <div className="max-w-4xl mx-auto space-y-6">
      <button onClick={() => navigate('/hospital')} className="flex items-center gap-2 text-white/60 hover:text-white">
        <ArrowLeft className="w-5 h-5" />
        Back to Dashboard
      </button>

      {filled && (
        <motion.div initial={{ opacity: 0, scale: reduced ? 1 : 0.96 }} animate={{ opacity: 1, scale: 1 }}
          className="glass p-8 rounded-4xl text-center bg-teal/10 border-2 border-teal/50"
        >
          <SuccessMoment
            title="All donor slots are filled"
            subtitle="No further donor alerts will be sent for this request. Please confirm each donation after it takes place."
          />
        </motion.div>
      )}

      <div className="glass p-8 rounded-4xl space-y-6">
        <div className="flex items-center justify-between">
          <h1 className="text-3xl font-bold">Request Tracker</h1>
          {!filled && (
            <button onClick={() => setShowCancel(true)} className="btn-secondary">Cancel Request</button>
          )}
        </div>

        <RequestLifecycleDiagram currentStatus={summary.status || 'OPEN'} />

        <div className="flex flex-col md:flex-row items-center gap-8">
          <ProgressRing value={summary.unitsAccepted ?? 0} max={summary.unitsNeeded ?? 1} />
          <BloodDropGauge
            filled={summary.unitsAccepted ?? 0}
            total={summary.unitsNeeded ?? 1}
            label="Donor slots filled"
          />
          <div className="flex-1 text-center md:text-left">
            <p className="text-white/60 mb-2">Current search radius</p>
            <p className="text-2xl font-bold">{summary.radiusKm ?? '—'} km</p>
          </div>
        </div>

        <h3 className="text-xl font-bold mb-4">Donor Responses</h3>
        {safeResponses.length === 0 ? (
          <p className="text-white/50 text-sm py-6 text-center">
            No donor responses yet. Alerts are being sent to eligible donors nearby.
          </p>
        ) : (
          <div className="space-y-3">
            {safeResponses.map((resp, i) => (
              <DonorRow key={resp.responseId} response={resp} index={i} requestId={id} onUpdate={loadTracker} />
            ))}
          </div>
        )}
      </div>

      <AnimatePresence>
        {showCancel && (
          <motion.div
            initial={backdropVars.initial}
            animate={backdropVars.animate}
            exit={backdropVars.exit}
            className="fixed inset-0 bg-black/80 backdrop-blur-md flex items-center justify-center p-4 z-50"
          >
            <motion.div
              initial={liftVars.initial}
              animate={liftVars.animate}
              exit={liftVars.exit}
              className="glass p-6 rounded-3xl max-w-md border border-white/15"
            >
              <h3 className="text-xl font-bold mb-4">Cancel Request?</h3>
              <p className="text-white/60 mb-6">This will notify all donors. This action cannot be undone.</p>
              <div className="flex gap-3">
                <button onClick={() => setShowCancel(false)} className="btn-secondary flex-1">
                  Keep Request
                </button>
                <button onClick={handleCancel} className="btn-primary flex-1 bg-crimson">
                  Cancel Request
                </button>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
};
