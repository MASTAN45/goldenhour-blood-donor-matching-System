import { useState, useEffect } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Building2, Search, Filter, Check, X, ShieldAlert,
  RotateCcw, ExternalLink, ChevronLeft, ChevronRight, Eye
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { AdminStepUpModal } from '../../components/AdminStepUpModal';
import { motion, AnimatePresence } from 'framer-motion';
import { getModalBackdropVariants, getModalLiftVariants, useReducedMotionSafe } from '../../motion';

export const AdminHospitals = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialStatus = searchParams.get('status') || 'ALL';

  const [hospitals, setHospitals] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [status, setStatus] = useState(initialStatus);
  const [search, setSearch] = useState('');
  const [city, setCity] = useState('');
  const [loading, setLoading] = useState(true);

  // Modal dialog states
  const [rejectId, setRejectId] = useState(null);
  const [rejectReason, setRejectReason] = useState('');
  const [suspendId, setSuspendId] = useState(null);
  const [suspendReason, setSuspendReason] = useState('');
  const [stepUpState, setStepUpState] = useState({ open: false, title: '', description: '', retry: null });

  const isStepUpError = (err) =>
    err?.message?.includes('STEP_UP_REQUIRED') || (err?.status === 403 && !err?.message?.includes('permission'));
  const [actionLoading, setActionLoading] = useState(false);

  const toast = useToast();
  const reduced = useReducedMotionSafe();
  const backdropVars = getModalBackdropVariants(reduced);
  const liftVars = getModalLiftVariants(reduced);

  const loadHospitals = async () => {
    setLoading(true);
    try {
      const res = await admin.getHospitals({
        status,
        city: city || undefined,
        search: search || undefined,
        page,
        size: 15
      });

      if (res && res.content) {
        setHospitals(res.content);
        setTotalPages(res.totalPages || 1);
        setTotalElements(res.totalElements || 0);
      } else if (Array.isArray(res)) {
        setHospitals(res);
        setTotalPages(1);
        setTotalElements(res.length);
      } else {
        setHospitals([]);
      }
    } catch (err) {
      toast(err.message || 'Failed to load hospitals', 'error');
      setHospitals([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadHospitals();
  }, [status, page]);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    setPage(0);
    loadHospitals();
  };

  const handleTabChange = (newStatus) => {
    setStatus(newStatus);
    setPage(0);
    setSearchParams(newStatus === 'ALL' ? {} : { status: newStatus });
  };

  const handleApprove = async (id) => {
    setActionLoading(true);
    try {
      await admin.verifyHospital(id);
      toast('Hospital credentials approved', 'success');
      loadHospitals();
    } catch (err) {
      toast(err.message || 'Failed to verify hospital', 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleRejectConfirm = async (e) => {
    e.preventDefault();
    if (!rejectReason.trim()) {
      toast('Please provide a reason for declining verification', 'error');
      return;
    }
    setActionLoading(true);
    try {
      await admin.rejectHospital(rejectId, rejectReason.trim());
      toast('Hospital verification declined', 'info');
      setRejectId(null);
      setRejectReason('');
      loadHospitals();
    } catch (err) {
      toast(err.message || 'Action failed', 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleSuspendConfirm = async (e) => {
    e.preventDefault();
    if (!suspendReason.trim()) {
      toast('Please provide a reason for suspension', 'error');
      return;
    }
    setActionLoading(true);
    try {
      await admin.suspendHospital(suspendId, suspendReason.trim());
      toast('Hospital account suspended', 'info');
      setSuspendId(null);
      setSuspendReason('');
      loadHospitals();
    } catch (err) {
      if (isStepUpError(err)) {
        const targetId = suspendId;
        const reasonText = suspendReason.trim();
        setStepUpState({
          open: true,
          title: 'Confirm Password to Suspend Hospital',
          description: 'Suspending a hospital requires admin password confirmation within the last 10 minutes.',
          retry: () => admin.suspendHospital(targetId, reasonText).then(() => {
            toast('Hospital account suspended', 'info');
            setSuspendId(null);
            setSuspendReason('');
            loadHospitals();
          }),
        });
      } else {
        toast(err.message || 'Action failed', 'error');
      }
    } finally {
      setActionLoading(false);
    }
  };

  const handleReactivate = async (id) => {
    setActionLoading(true);
    try {
      await admin.reactivateHospital(id);
      toast('Hospital account reactivated', 'success');
      loadHospitals();
    } catch (err) {
      if (isStepUpError(err)) {
        setStepUpState({
          open: true,
          title: 'Confirm Password to Reactivate Hospital',
          description: 'Reactivating a hospital requires admin password confirmation.',
          retry: () => admin.reactivateHospital(id).then(() => {
            toast('Hospital account reactivated', 'success');
            loadHospitals();
          }),
        });
      } else {
        toast(err.message || 'Failed to reactivate hospital', 'error');
      }
    } finally {
      setActionLoading(false);
    }
  };

  const tabs = [
    { key: 'ALL', label: 'All Hospitals' },
    { key: 'PENDING', label: 'Pending Review' },
    { key: 'VERIFIED', label: 'Verified' },
    { key: 'REJECTED', label: 'Declined' },
    { key: 'SUSPENDED', label: 'Suspended' }
  ];

  return (
    <div className="space-y-6 max-w-7xl">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-white">Hospital Directory</h1>
          <p className="text-sm text-white/60 mt-1">
            Review licensing, manage verification statuses, and monitor hospital dispatch privileges.
          </p>
        </div>
        <div className="text-xs text-white/50">
          Showing {hospitals.length} of {totalElements} registered facilities
        </div>
      </div>

      {/* Filter Tabs */}
      <div className="flex gap-2 overflow-x-auto pb-1">
        {tabs.map((t) => (
          <button
            key={t.key}
            onClick={() => handleTabChange(t.key)}
            className={`px-4 py-2 rounded-2xl text-xs font-semibold whitespace-nowrap transition-all ${
              status === t.key
                ? 'bg-gold text-midnight font-bold shadow-md'
                : 'glass text-white/70 hover:text-white hover:bg-white/10'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {/* Search and City Filter Bar */}
      <form onSubmit={handleSearchSubmit} className="grid grid-cols-1 md:grid-cols-12 gap-3">
        <div className="md:col-span-6 relative">
          <Search className="w-4 h-4 text-white/40 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            placeholder="Search by facility name, reg number, or email..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="w-full glass pl-10 pr-4 py-2.5 rounded-2xl text-sm text-white placeholder-white/40 focus:outline-none focus:ring-1 focus:ring-gold"
          />
        </div>
        <div className="md:col-span-4 relative">
          <Filter className="w-4 h-4 text-white/40 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            placeholder="Filter by city (e.g. Ongole)..."
            value={city}
            onChange={(e) => setCity(e.target.value)}
            className="w-full glass pl-10 pr-4 py-2.5 rounded-2xl text-sm text-white placeholder-white/40 focus:outline-none focus:ring-1 focus:ring-gold"
          />
        </div>
        <div className="md:col-span-2 flex gap-2">
          <button
            type="submit"
            className="w-full btn-primary text-xs py-2.5 rounded-2xl font-semibold flex items-center justify-center gap-1.5"
          >
            Filter
          </button>
          {(search || city) && (
            <button
              type="button"
              onClick={() => { setSearch(''); setCity(''); setPage(0); loadHospitals(); }}
              className="btn-secondary text-xs px-3 py-2.5 rounded-2xl"
              title="Clear filters"
            >
              Clear
            </button>
          )}
        </div>
      </form>

      {/* Hospital Table / Cards */}
      {loading ? (
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="skeleton h-20 rounded-2xl" />
          ))}
        </div>
      ) : hospitals.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center border border-white/10 max-w-md mx-auto">
          <Building2 className="w-10 h-10 text-white/40 mx-auto mb-3" />
          <h3 className="text-base font-bold text-white mb-1">No hospital records found</h3>
          <p className="text-xs text-white/60">
            No hospital facilities match the selected status or search criteria.
          </p>
        </div>
      ) : (
        <div className="glass rounded-3xl border border-white/10 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-white/5 border-b border-white/10 text-xs text-white/50 uppercase tracking-wider">
                <tr>
                  <th className="px-5 py-3.5">Facility</th>
                  <th className="px-5 py-3.5">Registration</th>
                  <th className="px-5 py-3.5">Location</th>
                  <th className="px-5 py-3.5">Contact</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {hospitals.map((h) => {
                  const isPending = h.status === 'PENDING';
                  const isVerified = h.status === 'VERIFIED';
                  const isSuspended = h.status === 'SUSPENDED';
                  const isRejected = h.status === 'REJECTED';

                  return (
                    <tr key={h.id} className="hover:bg-white/5 transition-colors">
                      <td className="px-5 py-4">
                        <Link
                          to={`/admin/hospitals/${h.id}`}
                          className="font-semibold text-white hover:text-gold transition-colors flex items-center gap-2"
                        >
                          <Building2 className="w-4 h-4 text-teal flex-shrink-0" />
                          <span>{h.name}</span>
                        </Link>
                        <p className="text-xs text-white/50 mt-0.5">{h.email}</p>
                      </td>
                      <td className="px-5 py-4 text-xs font-mono text-white/80 whitespace-nowrap">
                        {h.registrationNo || '—'}
                      </td>
                      <td className="px-5 py-4 text-xs text-white/80 whitespace-nowrap">
                        {h.city}{h.state ? `, ${h.state}` : ''}
                      </td>
                      <td className="px-5 py-4 text-xs text-white/70 whitespace-nowrap">
                        <a href={`tel:${h.phone}`} className="hover:text-gold">
                          {h.phone}
                        </a>
                      </td>
                      <td className="px-5 py-4 whitespace-nowrap">
                        <span className={`text-xs px-2.5 py-1 rounded-full font-semibold ${
                          isVerified
                            ? 'bg-teal/20 text-teal'
                            : isPending
                            ? 'bg-gold/20 text-gold'
                            : isSuspended
                            ? 'bg-purple-500/20 text-purple-300'
                            : 'bg-crimson/20 text-crimson'
                        }`}>
                          {h.status}
                        </span>
                      </td>
                      <td className="px-5 py-4 text-right whitespace-nowrap">
                        <div className="flex items-center justify-end gap-1.5">
                          <Link
                            to={`/admin/hospitals/${h.id}`}
                            className="p-1.5 rounded-xl hover:bg-white/10 text-white/70 hover:text-white"
                            title="View Full Profile"
                          >
                            <Eye className="w-4 h-4" />
                          </Link>

                          {isPending && (
                            <>
                              <button
                                type="button"
                                disabled={actionLoading}
                                onClick={() => handleApprove(h.id)}
                                className="btn-primary text-xs px-2.5 py-1 rounded-xl flex items-center gap-1"
                                title="Approve Verification"
                              >
                                <Check className="w-3.5 h-3.5" />
                                Approve
                              </button>
                              <button
                                type="button"
                                disabled={actionLoading}
                                onClick={() => setRejectId(h.id)}
                                className="btn-secondary text-crimson text-xs px-2.5 py-1 rounded-xl flex items-center gap-1"
                                title="Decline Verification"
                              >
                                <X className="w-3.5 h-3.5" />
                                Decline
                              </button>
                            </>
                          )}

                          {isVerified && (
                            <button
                              type="button"
                              disabled={actionLoading}
                              onClick={() => setSuspendId(h.id)}
                              className="text-xs px-2.5 py-1 rounded-xl glass text-crimson hover:bg-crimson/20 transition-colors"
                              title="Suspend Hospital Privileges"
                            >
                              Suspend
                            </button>
                          )}

                          {isSuspended && (
                            <button
                              type="button"
                              disabled={actionLoading}
                              onClick={() => handleReactivate(h.id)}
                              className="text-xs px-2.5 py-1 rounded-xl glass text-teal hover:bg-teal/20 transition-colors flex items-center gap-1"
                              title="Reactivate Account"
                            >
                              <RotateCcw className="w-3.5 h-3.5" />
                              Reactivate
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Pagination Controls */}
          {totalPages > 1 && (
            <div className="px-5 py-3 border-t border-white/10 flex items-center justify-between text-xs text-white/60">
              <span>Page {page + 1} of {totalPages}</span>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={page <= 0}
                  onClick={() => setPage(page - 1)}
                  className="btn-secondary px-3 py-1 rounded-xl disabled:opacity-40 flex items-center gap-1"
                >
                  <ChevronLeft className="w-3.5 h-3.5" />
                  Previous
                </button>
                <button
                  type="button"
                  disabled={page >= totalPages - 1}
                  onClick={() => setPage(page + 1)}
                  className="btn-secondary px-3 py-1 rounded-xl disabled:opacity-40 flex items-center gap-1"
                >
                  Next
                  <ChevronRight className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Reject Modal */}
      <AnimatePresence>
        {rejectId && (
          <motion.div
            initial={backdropVars.initial}
            animate={backdropVars.animate}
            exit={backdropVars.exit}
            className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/75 backdrop-blur-md"
          >
            <motion.div
              initial={liftVars.initial}
              animate={liftVars.animate}
              exit={liftVars.exit}
              className="glass max-w-md w-full p-6 rounded-3xl border border-white/20 space-y-4"
            >
              <h3 className="text-lg font-bold text-white">Decline Hospital Verification</h3>
              <p className="text-xs text-white/70">
                State the clinical or regulatory deficiency. This reason will be emailed to the hospital contact person.
              </p>
              <form onSubmit={handleRejectConfirm} className="space-y-4">
                <textarea
                  required
                  rows={4}
                  value={rejectReason}
                  onChange={(e) => setRejectReason(e.target.value)}
                  placeholder="e.g. Clinical establishment registration number could not be verified on state registry..."
                  className="w-full input-primary p-3 rounded-xl text-xs"
                />
                <div className="flex justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => { setRejectId(null); setRejectReason(''); }}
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
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Suspend Modal */}
      <AnimatePresence>
        {suspendId && (
          <motion.div
            initial={backdropVars.initial}
            animate={backdropVars.animate}
            exit={backdropVars.exit}
            className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/75 backdrop-blur-md"
          >
            <motion.div
              initial={liftVars.initial}
              animate={liftVars.animate}
              exit={liftVars.exit}
              className="glass max-w-md w-full p-6 rounded-3xl border border-white/20 space-y-4"
            >
              <h3 className="text-lg font-bold text-white">Suspend Hospital Account</h3>
              <p className="text-xs text-white/70">
                Suspending this hospital will instantly revoke all active session tokens and disable emergency request broadcasting.
              </p>
              <form onSubmit={handleSuspendConfirm} className="space-y-4">
                <textarea
                  required
                  rows={3}
                  value={suspendReason}
                  onChange={(e) => setSuspendReason(e.target.value)}
                  placeholder="Reason for regulatory or administrative suspension..."
                  className="w-full input-primary p-3 rounded-xl text-xs"
                />
                <div className="flex justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => { setSuspendId(null); setSuspendReason(''); }}
                    className="btn-secondary text-xs px-4 py-2 rounded-xl"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={actionLoading}
                    className="btn-primary bg-crimson hover:bg-crimson/80 text-xs px-4 py-2 rounded-xl"
                  >
                    Suspend Facility
                  </button>
                </div>
              </form>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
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
