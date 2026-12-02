import { useState, useEffect } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import {
  Building2, ArrowLeft, Phone, MapPin, ExternalLink,
  ShieldCheck, AlertTriangle, Users, FileText, Check,
  X, RotateCcw, Clock, Save
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { AdminStepUpModal } from '../../components/AdminStepUpModal';

export const AdminHospitalDetail = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const [hospital, setHospital] = useState(null);
  const [loading, setLoading] = useState(true);
  const [notes, setNotes] = useState('');
  const [savingNotes, setSavingNotes] = useState(false);
  const [actionLoading, setActionLoading] = useState(false);

  // Reject / Suspend modal
  const [showReject, setShowReject] = useState(false);
  const [rejectReason, setRejectReason] = useState('');
  const [showSuspend, setShowSuspend] = useState(false);
  const [suspendReason, setSuspendReason] = useState('');
  const [stepUpState, setStepUpState] = useState({ open: false, title: '', description: '', retry: null });

  const toast = useToast();

  const isStepUpError = (err) =>
    err?.message?.includes('STEP_UP_REQUIRED') || (err?.status === 403 && !err?.message?.includes('permission'));

  const loadData = async () => {
    setLoading(true);
    try {
      const data = await admin.getHospital(id);
      setHospital(data);
      setNotes(data.adminNotes || '');
    } catch (err) {
      toast(err.message || 'Failed to load hospital details', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [id]);

  const handleSaveNotes = async (e) => {
    e.preventDefault();
    setSavingNotes(true);
    try {
      await admin.updateHospitalNotes(id, notes);
      toast('Admin notes saved', 'success');
    } catch (err) {
      toast(err.message || 'Failed to save notes', 'error');
    } finally {
      setSavingNotes(false);
    }
  };

  const handleVerify = async () => {
    setActionLoading(true);
    try {
      await admin.verifyHospital(id);
      toast('Hospital credentials approved', 'success');
      loadData();
    } catch (err) {
      toast(err.message || 'Verification failed', 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleReject = async (e) => {
    e.preventDefault();
    if (!rejectReason.trim()) return;
    setActionLoading(true);
    try {
      await admin.rejectHospital(id, rejectReason.trim());
      toast('Hospital verification declined', 'info');
      setShowReject(false);
      loadData();
    } catch (err) {
      toast(err.message || 'Action failed', 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleSuspend = async (e) => {
    e.preventDefault();
    if (!suspendReason.trim()) return;
    setActionLoading(true);
    try {
      await admin.suspendHospital(id, suspendReason.trim());
      toast('Hospital account suspended', 'info');
      setShowSuspend(false);
      loadData();
    } catch (err) {
      if (isStepUpError(err)) {
        setStepUpState({
          open: true,
          title: 'Confirm Password to Suspend Hospital',
          description: 'Suspending a hospital account requires admin password confirmation.',
          retry: () => admin.suspendHospital(id, suspendReason.trim()).then(() => {
            toast('Hospital account suspended', 'info');
            setShowSuspend(false);
            loadData();
          }),
        });
      } else {
        toast(err.message || 'Suspension failed', 'error');
      }
    } finally {
      setActionLoading(false);
    }
  };

  const handleReactivate = async () => {
    setActionLoading(true);
    try {
      await admin.reactivateHospital(id);
      toast('Hospital account reactivated', 'success');
      loadData();
    } catch (err) {
      if (isStepUpError(err)) {
        setStepUpState({
          open: true,
          title: 'Confirm Password to Reactivate Hospital',
          description: 'Reactivating a hospital account requires admin password confirmation.',
          retry: () => admin.reactivateHospital(id).then(() => {
            toast('Hospital account reactivated', 'success');
            loadData();
          }),
        });
      } else {
        toast(err.message || 'Reactivation failed', 'error');
      }
    } finally {
      setActionLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="space-y-6 max-w-4xl mx-auto">
        <div className="skeleton h-8 w-48 rounded-xl" />
        <div className="glass p-8 rounded-3xl space-y-4">
          <div className="skeleton h-10 w-72 rounded-xl" />
          <div className="skeleton h-24 rounded-2xl" />
        </div>
      </div>
    );
  }

  if (!hospital) {
    return (
      <div className="glass p-12 rounded-3xl text-center max-w-md mx-auto space-y-4">
        <AlertTriangle className="w-12 h-12 text-crimson mx-auto" />
        <h2 className="text-lg font-bold text-white">Hospital Not Found</h2>
        <p className="text-xs text-white/60">The requested facility ID does not exist in the registry.</p>
        <Link to="/admin/hospitals" className="btn-secondary text-xs px-4 py-2 rounded-xl inline-block">
          Return to Hospitals
        </Link>
      </div>
    );
  }

  const isPending = hospital.status === 'PENDING';
  const isVerified = hospital.status === 'VERIFIED';
  const isSuspended = hospital.status === 'SUSPENDED';

  return (
    <div className="space-y-6 max-w-4xl mx-auto">
      {/* Top back navigation */}
      <Link
        to="/admin/hospitals"
        className="inline-flex items-center gap-2 text-xs text-white/60 hover:text-white transition-colors"
      >
        <ArrowLeft className="w-4 h-4" />
        Back to Hospital Directory
      </Link>

      {/* Main Facility Banner */}
      <div className="glass p-6 md:p-8 rounded-3xl border border-white/10 space-y-6">
        <div className="flex flex-col md:flex-row md:items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-2xl md:text-3xl font-bold text-white tracking-tight">
                {hospital.name}
              </h1>
              <span className={`text-xs px-3 py-1 rounded-full font-semibold ${
                isVerified
                  ? 'bg-teal/20 text-teal'
                  : isPending
                  ? 'bg-gold/20 text-gold'
                  : isSuspended
                  ? 'bg-purple-500/20 text-purple-300'
                  : 'bg-crimson/20 text-crimson'
              }`}>
                {hospital.status}
              </span>
            </div>
            <p className="text-xs text-white/60 mt-1">
              {hospital.type || 'HOSPITAL'} &bull; Reg: <span className="font-mono text-white/80">{hospital.registrationNo}</span>
            </p>
          </div>

          {/* Quick Status Action Controls */}
          <div className="flex items-center gap-2 flex-wrap">
            {isPending && (
              <>
                <button
                  type="button"
                  disabled={actionLoading}
                  onClick={handleVerify}
                  className="btn-primary text-xs px-3.5 py-2 rounded-xl flex items-center gap-1.5"
                >
                  <Check className="w-4 h-4" />
                  Approve Verification
                </button>
                <button
                  type="button"
                  disabled={actionLoading}
                  onClick={() => setShowReject(true)}
                  className="btn-secondary text-crimson text-xs px-3.5 py-2 rounded-xl flex items-center gap-1.5"
                >
                  <X className="w-4 h-4" />
                  Decline
                </button>
              </>
            )}

            {isVerified && (
              <button
                type="button"
                disabled={actionLoading}
                onClick={() => setShowSuspend(true)}
                className="text-xs px-3.5 py-2 rounded-xl glass text-crimson hover:bg-crimson/20 transition-colors"
              >
                Suspend Account
              </button>
            )}

            {isSuspended && (
              <button
                type="button"
                disabled={actionLoading}
                onClick={handleReactivate}
                className="text-xs px-3.5 py-2 rounded-xl glass text-teal hover:bg-teal/20 transition-colors flex items-center gap-1.5"
              >
                <RotateCcw className="w-4 h-4" />
                Reactivate Account
              </button>
            )}
          </div>
        </div>

        {/* Reason notice if rejected */}
        {hospital.rejectionReason && (
          <div className="p-4 rounded-2xl bg-crimson/10 border border-crimson/30 text-xs text-crimson">
            <strong>Rejection Reason:</strong> {hospital.rejectionReason}
          </div>
        )}

        {/* Facility Details Grid */}
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-4 pt-4 border-t border-white/10 text-xs">
          <div>
            <span className="text-white/40 block mb-1">Administrative Email</span>
            <span className="font-medium text-white">{hospital.email}</span>
          </div>
          <div>
            <span className="text-white/40 block mb-1">Primary Phone</span>
            <a href={`tel:${hospital.phone}`} className="font-medium text-gold hover:underline">
              {hospital.phone}
            </a>
          </div>
          <div>
            <span className="text-white/40 block mb-1">Emergency Dispatch Contact</span>
            <span className="font-medium text-white">{hospital.emergencyContact || '—'}</span>
          </div>
          <div>
            <span className="text-white/40 block mb-1">Blood Bank Phone</span>
            <span className="font-medium text-white">{hospital.bloodBankPhone || '—'}</span>
          </div>
          <div>
            <span className="text-white/40 block mb-1">24x7 Facility</span>
            <span className="font-medium text-white">{hospital.is24x7 ? 'Yes' : 'No'}</span>
          </div>
          <div>
            <span className="text-white/40 block mb-1">Registered Since</span>
            <span className="font-medium text-white">
              {hospital.createdAt ? new Date(hospital.createdAt).toLocaleDateString() : '—'}
            </span>
          </div>
        </div>

        {/* Physical Address & Map */}
        <div className="pt-4 border-t border-white/10 flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs">
          <div className="flex items-start gap-2">
            <MapPin className="w-4 h-4 text-teal flex-shrink-0 mt-0.5" />
            <div>
              <p className="text-white font-medium">
                {hospital.address}, {hospital.city}{hospital.state ? `, ${hospital.state}` : ''} {hospital.postalCode || ''}
              </p>
              {hospital.latitude && hospital.longitude && (
                <p className="text-white/40 mt-0.5">
                  Coordinates: {hospital.latitude.toFixed(4)}, {hospital.longitude.toFixed(4)}
                </p>
              )}
            </div>
          </div>
          {hospital.latitude && hospital.longitude && (
            <a
              href={`https://www.google.com/maps?q=${hospital.latitude},${hospital.longitude}`}
              target="_blank"
              rel="noopener noreferrer"
              className="text-xs text-gold hover:underline flex items-center gap-1 flex-shrink-0"
            >
              Open in Google Maps
              <ExternalLink className="w-3.5 h-3.5" />
            </a>
          )}
        </div>
      </div>

      {/* Staff & Contact Persons Section */}
      <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
        <div className="flex items-center gap-2">
          <Users className="w-5 h-5 text-teal" />
          <h2 className="text-base font-semibold text-white">
            Authorized Clinical Staff ({hospital.staff?.length || 0})
          </h2>
        </div>

        {!hospital.staff || hospital.staff.length === 0 ? (
          <p className="text-xs text-white/50 py-2">No staff members listed yet.</p>
        ) : (
          <div className="divide-y divide-white/5">
            {hospital.staff.map((s) => (
              <div key={s.id} className="py-2.5 flex items-center justify-between text-xs">
                <div>
                  <p className="font-medium text-white">{s.name}</p>
                  <p className="text-white/50">{s.role}</p>
                </div>
                <div className="text-right">
                  <a href={`tel:${s.phone}`} className="text-gold hover:underline block font-mono">
                    {s.phone}
                  </a>
                  {s.email && <span className="text-white/40 text-[11px]">{s.email}</span>}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Internal Admin Notes */}
      <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
        <div className="flex items-center gap-2">
          <FileText className="w-5 h-5 text-gold" />
          <h2 className="text-base font-semibold text-white">Internal Administrator Notes</h2>
        </div>
        <form onSubmit={handleSaveNotes} className="space-y-3">
          <textarea
            rows={4}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Confidential notes on clinical compliance, license verification, or contact logs..."
            className="w-full input-primary p-3 rounded-xl text-xs"
          />
          <div className="flex justify-end">
            <button
              type="submit"
              disabled={savingNotes}
              className="btn-primary text-xs px-4 py-2 rounded-xl flex items-center gap-1.5"
            >
              <Save className="w-3.5 h-3.5" />
              {savingNotes ? 'Saving...' : 'Save Notes'}
            </button>
          </div>
        </form>
      </div>

      {/* Reject Modal */}
      {showReject && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
          <div className="glass max-w-md w-full p-6 rounded-3xl border border-white/20 space-y-4">
            <h3 className="text-lg font-bold text-white">Decline Hospital Verification</h3>
            <p className="text-xs text-white/70">
              State the reason for declining verification. This will be recorded and communicated.
            </p>
            <form onSubmit={handleReject} className="space-y-4">
              <textarea
                required
                rows={4}
                value={rejectReason}
                onChange={(e) => setRejectReason(e.target.value)}
                placeholder="Clinical or administrative reason..."
                className="w-full input-primary p-3 rounded-xl text-xs"
              />
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowReject(false)}
                  className="btn-secondary text-xs px-4 py-2 rounded-xl"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={actionLoading}
                  className="btn-primary bg-crimson hover:bg-crimson/80 text-xs px-4 py-2 rounded-xl"
                >
                  Confirm Decline
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Suspend Modal */}
      {showSuspend && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
          <div className="glass max-w-md w-full p-6 rounded-3xl border border-white/20 space-y-4">
            <h3 className="text-lg font-bold text-white">Suspend Hospital Account</h3>
            <p className="text-xs text-white/70">
              Suspends dispatch privileges and terminates active sessions.
            </p>
            <form onSubmit={handleSuspend} className="space-y-4">
              <textarea
                required
                rows={3}
                value={suspendReason}
                onChange={(e) => setSuspendReason(e.target.value)}
                placeholder="Reason for suspension..."
                className="w-full input-primary p-3 rounded-xl text-xs"
              />
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowSuspend(false)}
                  className="btn-secondary text-xs px-4 py-2 rounded-xl"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={actionLoading}
                  className="btn-primary bg-crimson hover:bg-crimson/80 text-xs px-4 py-2 rounded-xl"
                >
                  Confirm Suspension
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
      <AdminStepUpModal
        open={stepUpState.open}
        title={stepUpState.title}
        description={stepUpState.description}
        onClose={() => setStepUpState({ open: false, title: '', description: '', retry: null })}
        onConfirmed={async () => {
          const retry = stepUpState.retry;
          setStepUpState({ open: false, title: '', description: '', retry: null });
          if (retry) {
            try {
              await retry();
            } catch (e) {
              toast(e.message || 'Action failed after confirmation', 'error');
            }
          }
        }}
      />
    </div>
  );
};
