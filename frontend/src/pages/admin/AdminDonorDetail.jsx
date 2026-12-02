import { useState, useEffect } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  Users, ArrowLeft, Droplet, Phone, Mail, ShieldAlert,
  AlertTriangle, Check, X, RotateCcw, Eye, EyeOff, Save,
  Clock, Award, History, HeartHandshake, Lock
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { AdminStepUpModal } from '../../components/AdminStepUpModal';

export const AdminDonorDetail = () => {
  const { id } = useParams();
  const [donor, setDonor] = useState(null);
  const [loading, setLoading] = useState(true);
  const [notes, setNotes] = useState('');
  const [savingNotes, setSavingNotes] = useState(false);
  const [actionLoading, setActionLoading] = useState(false);

  // Reveal modal and revealed state
  const [showRevealModal, setShowRevealModal] = useState(false);
  const [revealReason, setRevealReason] = useState('EMERGENCY_DISPATCH');
  const [customReason, setCustomReason] = useState('');
  const [revealedData, setRevealedData] = useState(null);

  // Suspend modal
  const [showSuspendModal, setShowSuspendModal] = useState(false);
  const [suspendReason, setSuspendReason] = useState('');

  // Step-up modal
  const [stepUpState, setStepUpState] = useState({ open: false, title: '', description: '', retry: null });

  const toast = useToast();

  const isStepUpError = (err) =>
    err?.message?.includes('STEP_UP_REQUIRED') || (err?.status === 403 && !err?.message?.includes('permission'));

  const loadData = async () => {
    setLoading(true);
    try {
      const data = await admin.getDonor(id);
      setDonor(data);
      setNotes(data.adminNotes || '');
    } catch (err) {
      toast(err.message || 'Failed to load donor details', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [id]);

  const handleRevealSubmit = async (e) => {
    e.preventDefault();
    const finalReason = revealReason === 'OTHER' ? customReason.trim() : revealReason;
    if (!finalReason) {
      toast('Please document the justification for revealing contact details', 'error');
      return;
    }

    setActionLoading(true);
    try {
      const res = await admin.revealDonor(id, finalReason);
      setRevealedData(res);
      setShowRevealModal(false);
      toast('Contact details revealed and recorded to audit log', 'warning');
    } catch (err) {
      if (isStepUpError(err)) {
        setStepUpState({
          open: true,
          title: 'Confirm Password to Reveal Contact Info',
          description: 'Accessing donor PII requires admin password confirmation within the last 10 minutes.',
          retry: () => admin.revealDonor(id, finalReason).then((res) => {
            setRevealedData(res);
            setShowRevealModal(false);
            toast('Contact details revealed and recorded to audit log', 'warning');
          }),
        });
      } else {
        toast(err.message || 'Failed to reveal donor contact', 'error');
      }
    } finally {
      setActionLoading(false);
    }
  };

  const handleSaveNotes = async (e) => {
    e.preventDefault();
    setSavingNotes(true);
    try {
      await admin.updateDonorNotes(id, notes);
      toast('Donor notes updated', 'success');
    } catch (err) {
      toast(err.message || 'Failed to save notes', 'error');
    } finally {
      setSavingNotes(false);
    }
  };

  const handleSuspendConfirm = async (e) => {
    e.preventDefault();
    if (!suspendReason.trim()) return;
    setActionLoading(true);
    try {
      await admin.suspendDonor(id, suspendReason.trim());
      toast('Donor account suspended', 'info');
      setShowSuspendModal(false);
      loadData();
    } catch (err) {
      if (isStepUpError(err)) {
        setStepUpState({
          open: true,
          title: 'Confirm Password to Suspend Donor',
          description: 'Suspending a donor account requires admin password confirmation.',
          retry: () => admin.suspendDonor(id, suspendReason.trim()).then(() => {
            toast('Donor account suspended', 'info');
            setShowSuspendModal(false);
            loadData();
          }),
        });
      } else {
        toast(err.message || 'Action failed', 'error');
      }
    } finally {
      setActionLoading(false);
    }
  };

  const handleReactivate = async () => {
    setActionLoading(true);
    try {
      await admin.reactivateDonor(id);
      toast('Donor account reactivated', 'success');
      loadData();
    } catch (err) {
      if (isStepUpError(err)) {
        setStepUpState({
          open: true,
          title: 'Confirm Password to Reactivate Donor',
          description: 'Reactivating a donor account requires admin password confirmation.',
          retry: () => admin.reactivateDonor(id).then(() => {
            toast('Donor account reactivated', 'success');
            loadData();
          }),
        });
      } else {
        toast(err.message || 'Action failed', 'error');
      }
    } finally {
      setActionLoading(false);
    }
  };

  const formatBloodGroup = (bg) => {
    if (!bg) return '—';
    return bg.replace('_POSITIVE', '+').replace('_NEGATIVE', '-');
  };

  if (loading) {
    return (
      <div className="space-y-6 max-w-4xl mx-auto">
        <div className="skeleton h-8 w-48 rounded-xl" />
        <div className="glass p-8 rounded-3xl space-y-4">
          <div className="skeleton h-10 w-64 rounded-xl" />
          <div className="skeleton h-24 rounded-2xl" />
        </div>
      </div>
    );
  }

  if (!donor) {
    return (
      <div className="glass p-12 rounded-3xl text-center max-w-md mx-auto space-y-4">
        <AlertTriangle className="w-12 h-12 text-crimson mx-auto" />
        <h2 className="text-lg font-bold text-white">Donor Not Found</h2>
        <p className="text-xs text-white/60">No donor record was found for this ID.</p>
        <Link to="/admin/donors" className="btn-secondary text-xs px-4 py-2 rounded-xl inline-block">
          Return to Donor Roster
        </Link>
      </div>
    );
  }

  const isSuspended = donor.status === 'SUSPENDED';

  return (
    <div className="space-y-6 max-w-4xl mx-auto">
      {/* Back button */}
      <Link
        to="/admin/donors"
        className="inline-flex items-center gap-2 text-xs text-white/60 hover:text-white transition-colors"
      >
        <ArrowLeft className="w-4 h-4" />
        Back to Donor Roster
      </Link>

      {/* Main Profile Header Banner */}
      <div className="glass p-6 md:p-8 rounded-3xl border border-white/10 space-y-6">
        <div className="flex flex-col md:flex-row md:items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-2xl md:text-3xl font-bold text-white tracking-tight">
                {donor.fullName}
              </h1>
              <span className="text-xs font-bold px-3 py-1 rounded-full bg-crimson/20 text-crimson inline-flex items-center gap-1">
                <Droplet className="w-3 h-3 fill-crimson" />
                {formatBloodGroup(donor.bloodGroup)}
              </span>
              <span className={`text-xs px-3 py-1 rounded-full font-semibold ${
                donor.status === 'AVAILABLE'
                  ? 'bg-teal/20 text-teal'
                  : donor.status === 'COOLDOWN'
                  ? 'bg-gold/20 text-gold'
                  : isSuspended
                  ? 'bg-purple-500/20 text-purple-300'
                  : 'bg-white/10 text-white/60'
              }`}>
                {donor.status?.replace(/_/g, ' ')}
              </span>
            </div>
            <p className="text-xs text-white/60 mt-1">
              Gender: {donor.gender || '—'} &bull; Weight: {donor.weightKg ? `${donor.weightKg} kg` : '—'} &bull; Location: {donor.city || '—'}
            </p>
          </div>

          {/* Action button */}
          <div className="flex items-center gap-2">
            {!isSuspended ? (
              <button
                type="button"
                disabled={actionLoading}
                onClick={() => setShowSuspendModal(true)}
                className="text-xs px-3.5 py-2 rounded-xl glass text-crimson hover:bg-crimson/20 transition-colors"
              >
                Suspend Donor
              </button>
            ) : (
              <button
                type="button"
                disabled={actionLoading}
                onClick={handleReactivate}
                className="text-xs px-3.5 py-2 rounded-xl glass text-teal hover:bg-teal/20 transition-colors flex items-center gap-1.5"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Reactivate Donor
              </button>
            )}
          </div>
        </div>

        {/* Quick Metrics */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 pt-4 border-t border-white/10 text-xs">
          <div>
            <span className="text-white/40 block mb-1">Reliability Score</span>
            <span className="text-base font-bold text-white font-mono">{donor.reliabilityScore}%</span>
          </div>
          <div>
            <span className="text-white/40 block mb-1">Total Donations</span>
            <span className="text-base font-bold text-white font-mono">{donor.totalDonations}</span>
          </div>
          <div>
            <span className="text-white/40 block mb-1">Units Donated</span>
            <span className="text-base font-bold text-white font-mono">{donor.totalUnitsDonated} units</span>
          </div>
          <div>
            <span className="text-white/40 block mb-1">No-Shows</span>
            <span className="text-base font-bold text-white font-mono">{donor.noShowCount}</span>
          </div>
        </div>
      </div>

      {/* Contact Information & Audited Reveal Section */}
      <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Lock className="w-4 h-4 text-gold" />
            <h2 className="text-base font-semibold text-white">Donor Contact Information</h2>
          </div>
          {!revealedData ? (
            <button
              type="button"
              onClick={() => setShowRevealModal(true)}
              className="btn-secondary text-xs px-3 py-1.5 rounded-xl flex items-center gap-1.5 text-gold hover:text-white"
            >
              <Eye className="w-3.5 h-3.5" />
              Reveal Contact Info (Audited)
            </button>
          ) : (
            <span className="text-[11px] px-2.5 py-1 rounded-full bg-gold/20 text-gold font-medium">
              Revealed &bull; Access Logged
            </span>
          )}
        </div>

        {/* Masked vs Revealed Contact Details */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 text-xs pt-2">
          <div className="glass p-3.5 rounded-2xl">
            <span className="text-white/40 block mb-1">Phone Number</span>
            {revealedData ? (
              <a href={`tel:${revealedData.phone}`} className="font-mono text-gold hover:underline font-bold">
                {revealedData.phone}
              </a>
            ) : (
              <span className="font-mono text-white/80">{donor.phoneMasked || '******'}</span>
            )}
          </div>

          <div className="glass p-3.5 rounded-2xl">
            <span className="text-white/40 block mb-1">Email Address</span>
            {revealedData ? (
              <a href={`mailto:${revealedData.email}`} className="font-mono text-gold hover:underline font-bold">
                {revealedData.email}
              </a>
            ) : (
              <span className="font-mono text-white/80">{donor.emailMasked || '***@***'}</span>
            )}
          </div>

          <div className="glass p-3.5 rounded-2xl">
            <span className="text-white/40 block mb-1">Emergency Contact</span>
            <p className="font-medium text-white">{donor.emergencyContactName || 'None listed'}</p>
            {revealedData ? (
              <a href={`tel:${revealedData.emergencyContactPhone}`} className="font-mono text-gold hover:underline text-[11px] block mt-0.5">
                {revealedData.emergencyContactPhone || '—'}
              </a>
            ) : (
              <span className="font-mono text-white/50 text-[11px] block mt-0.5">
                {donor.emergencyContactPhoneMasked || '—'}
              </span>
            )}
          </div>
        </div>
      </div>

      {/* Clinical Eligibility & Compliance Checklist */}
      <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
        <h2 className="text-base font-semibold text-white">Eligibility & Clinical Readiness</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-3 text-xs">
          <div className="glass p-3 rounded-2xl flex items-center justify-between">
            <span className="text-white/70">Health Declaration</span>
            {donor.healthDeclarationOk ? (
              <Check className="w-4 h-4 text-teal" />
            ) : (
              <X className="w-4 h-4 text-crimson" />
            )}
          </div>
          <div className="glass p-3 rounded-2xl flex items-center justify-between">
            <span className="text-white/70">Location Consent</span>
            {donor.locationConsent ? (
              <Check className="w-4 h-4 text-teal" />
            ) : (
              <X className="w-4 h-4 text-crimson" />
            )}
          </div>
          <div className="glass p-3 rounded-2xl flex items-center justify-between">
            <span className="text-white/70">Weight &ge; 50 kg</span>
            {donor.weightKg && donor.weightKg >= 50 ? (
              <Check className="w-4 h-4 text-teal" />
            ) : (
              <X className="w-4 h-4 text-crimson" />
            )}
          </div>
          <div className="glass p-3 rounded-2xl flex items-center justify-between">
            <span className="text-white/70">Dispatch Available</span>
            {donor.available ? (
              <Check className="w-4 h-4 text-teal" />
            ) : (
              <X className="w-4 h-4 text-crimson" />
            )}
          </div>
        </div>
      </div>

      {/* Verified Donation History */}
      <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
        <div className="flex items-center gap-2">
          <Award className="w-5 h-5 text-teal" />
          <h2 className="text-base font-semibold text-white">
            Verified Clinical Donation History ({donor.donationHistory?.length || 0})
          </h2>
        </div>

        {!donor.donationHistory || donor.donationHistory.length === 0 ? (
          <p className="text-xs text-white/50 py-2">No verified donation records on file.</p>
        ) : (
          <div className="divide-y divide-white/5">
            {donor.donationHistory.map(dh => (
              <div key={dh.id} className="py-2.5 flex items-center justify-between text-xs">
                <div>
                  <p className="font-medium text-white">{dh.hospitalName}</p>
                  <p className="text-white/50">{dh.bloodComponent} &bull; {dh.units} unit(s)</p>
                </div>
                <div className="text-right">
                  <span className="text-white/80 font-mono block">
                    {dh.donationDate ? new Date(dh.donationDate).toLocaleDateString() : '—'}
                  </span>
                  <span className="text-teal text-[11px]">Verified by {dh.verifiedBy}</span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Internal Admin Notes */}
      <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
        <div className="flex items-center gap-2">
          <ShieldAlert className="w-5 h-5 text-gold" />
          <h2 className="text-base font-semibold text-white">Internal Administrator Notes</h2>
        </div>
        <form onSubmit={handleSaveNotes} className="space-y-3">
          <textarea
            rows={3}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Administrative remarks regarding donor conduct, dispatch notes, or verifications..."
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

      {/* Audited Reveal Modal */}
      {showRevealModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
          <div className="glass max-w-md w-full p-6 rounded-3xl border border-gold/30 space-y-4 shadow-2xl">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-2xl bg-gold/20 flex items-center justify-center text-gold flex-shrink-0">
                <Lock className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-base font-bold text-white">Reveal Donor Contact Details</h3>
                <p className="text-[11px] text-gold font-medium">Audited Clinical Access</p>
              </div>
            </div>

            <div className="p-3.5 rounded-2xl bg-gold/10 border border-gold/30 text-xs text-white/80 space-y-1">
              <p className="font-semibold text-gold">Access Log Notification</p>
              <p className="text-[11px] text-white/70">
                To protect donor privacy, revealing unmasked phone numbers and email addresses is logged in the immutable audit trail with your administrator ID, IP address, and stated justification.
              </p>
            </div>

            <form onSubmit={handleRevealSubmit} className="space-y-4">
              <div>
                <label className="text-xs text-white/70 block mb-1.5">Justification Category</label>
                <select
                  value={revealReason}
                  onChange={(e) => setRevealReason(e.target.value)}
                  className="w-full glass px-3 py-2.5 rounded-xl text-xs text-white focus:outline-none focus:ring-1 focus:ring-gold"
                >
                  <option value="EMERGENCY_DISPATCH" className="bg-midnight text-white">Emergency Request Direct Contact</option>
                  <option value="DONOR_DIRECT_REQUEST" className="bg-midnight text-white">Donor Requested Profile Assistance</option>
                  <option value="FRAUD_INVESTIGATION" className="bg-midnight text-white">Fraud or Incident Investigation</option>
                  <option value="AUDIT_COMPLIANCE" className="bg-midnight text-white">Regulatory Audit Compliance</option>
                  <option value="OTHER" className="bg-midnight text-white">Other Justification (Specify below)</option>
                </select>
              </div>

              {revealReason === 'OTHER' && (
                <div>
                  <label className="text-xs text-white/70 block mb-1.5">Detailed Explanation</label>
                  <textarea
                    required
                    rows={2}
                    value={customReason}
                    onChange={(e) => setCustomReason(e.target.value)}
                    placeholder="Enter explicit operational rationale..."
                    className="w-full input-primary p-2.5 rounded-xl text-xs"
                  />
                </div>
              )}

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowRevealModal(false)}
                  className="btn-secondary text-xs px-4 py-2 rounded-xl"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={actionLoading}
                  className="btn-primary text-xs px-4 py-2 rounded-xl"
                >
                  Confirm &amp; Access Data
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Suspend Modal */}
      {showSuspendModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
          <div className="glass max-w-md w-full p-6 rounded-3xl border border-white/20 space-y-4">
            <h3 className="text-base font-bold text-white">Suspend Donor Account</h3>
            <p className="text-xs text-white/70">
              Suspends the donor account and revokes active session credentials.
            </p>
            <form onSubmit={handleSuspendConfirm} className="space-y-4">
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
                  onClick={() => setShowSuspendModal(false)}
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
