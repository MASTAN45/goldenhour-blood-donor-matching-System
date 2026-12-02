import { useState, useEffect } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  Activity, ArrowLeft, Droplet, Building2, Phone, Clock,
  AlertTriangle, CheckCircle2, Users, X, ShieldAlert, FileText
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';

export const AdminRequestDetail = () => {
  const { id } = useParams();
  const [request, setRequest] = useState(null);
  const [loading, setLoading] = useState(true);
  const [showCancelModal, setShowCancelModal] = useState(false);
  const [cancelReason, setCancelReason] = useState('');
  const [actionLoading, setActionLoading] = useState(false);

  const toast = useToast();

  const loadData = async () => {
    setLoading(true);
    try {
      const data = await admin.getRequest(id);
      setRequest(data);
    } catch (err) {
      toast(err.message || 'Failed to load request details', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [id]);

  const handleCancelSubmit = async (e) => {
    e.preventDefault();
    if (!cancelReason.trim()) {
      toast('Please provide a reason for cancelling this request', 'error');
      return;
    }

    setActionLoading(true);
    try {
      await admin.cancelRequest(id, cancelReason.trim());
      toast('Request cancelled by administrator', 'info');
      setShowCancelModal(false);
      loadData();
    } catch (err) {
      toast(err.message || 'Failed to cancel request', 'error');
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

  if (!request) {
    return (
      <div className="glass p-12 rounded-3xl text-center max-w-md mx-auto space-y-4">
        <AlertTriangle className="w-12 h-12 text-crimson mx-auto" />
        <h2 className="text-lg font-bold text-white">Request Not Found</h2>
        <p className="text-xs text-white/60">No blood request record was found for this ID.</p>
        <Link to="/admin/requests" className="btn-secondary text-xs px-4 py-2 rounded-xl inline-block">
          Return to Requests
        </Link>
      </div>
    );
  }

  const isCritical = request.urgency === 'CRITICAL';
  const isOpen = request.status === 'OPEN' || request.status === 'PARTIALLY_FILLED';
  const isFilled = request.status === 'FILLED' || request.status === 'FULFILLED';
  const isCancelled = request.status === 'CANCELLED';

  return (
    <div className="space-y-6 max-w-4xl mx-auto">
      {/* Back button */}
      <Link
        to="/admin/requests"
        className="inline-flex items-center gap-2 text-xs text-white/60 hover:text-white transition-colors"
      >
        <ArrowLeft className="w-4 h-4" />
        Back to Blood Requests
      </Link>

      {/* Main Request Banner */}
      <div className="glass p-6 md:p-8 rounded-3xl border border-white/10 space-y-6">
        <div className="flex flex-col md:flex-row md:items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-2xl md:text-3xl font-bold text-white tracking-tight">
                Request #{request.id}
              </h1>
              <span className="text-xs font-bold px-3 py-1 rounded-full bg-crimson/20 text-crimson inline-flex items-center gap-1">
                <Droplet className="w-3 h-3 fill-crimson" />
                {formatBloodGroup(request.bloodGroupNeeded)}
              </span>
              <span className={`text-xs px-3 py-1 rounded-full font-semibold ${
                isCritical
                  ? 'bg-crimson/20 text-crimson'
                  : 'bg-gold/20 text-gold'
              }`}>
                {request.urgency}
              </span>
              <span className={`text-xs px-3 py-1 rounded-full font-semibold ${
                isOpen
                  ? 'bg-teal/20 text-teal'
                  : isFilled
                  ? 'bg-green-500/20 text-green-300'
                  : 'bg-white/10 text-white/60'
              }`}>
                {request.status?.replace(/_/g, ' ')}
              </span>
            </div>
            <p className="text-xs text-white/60 mt-1">
              Patient: <span className="font-semibold text-white/90">{request.patientNameMasked}</span> &bull; Component: {request.component?.replace(/_/g, ' ')}
            </p>
          </div>

          {/* Action button */}
          {isOpen && (
            <button
              type="button"
              disabled={actionLoading}
              onClick={() => setShowCancelModal(true)}
              className="text-xs px-3.5 py-2 rounded-xl glass text-crimson hover:bg-crimson/20 transition-colors whitespace-nowrap"
            >
              Cancel Request (Admin Override)
            </button>
          )}
        </div>

        {/* Hospital Info & Clinical Details */}
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 pt-4 border-t border-white/10 text-xs">
          <div>
            <span className="text-white/40 block mb-1">Requesting Facility</span>
            {request.hospitalId ? (
              <Link
                to={`/admin/hospitals/${request.hospitalId}`}
                className="font-semibold text-gold hover:underline block"
              >
                {request.hospitalName}
              </Link>
            ) : (
              <span className="font-semibold text-white">{request.hospitalName}</span>
            )}
            <span className="text-white/50">{request.hospitalCity}</span>
          </div>

          <div>
            <span className="text-white/40 block mb-1">Hospital Contact Phone</span>
            <a href={`tel:${request.hospitalPhone}`} className="font-mono text-white/90 hover:text-gold block">
              {request.hospitalPhone || '—'}
            </a>
          </div>

          <div>
            <span className="text-white/40 block mb-1">Units (Accepted / Needed)</span>
            <span className="text-base font-bold text-white font-mono">
              {request.unitsAccepted} / {request.unitsNeeded} units
            </span>
          </div>

          <div>
            <span className="text-white/40 block mb-1">Reach Within Limit</span>
            <span className="text-white font-medium">
              {request.reachWithinMinutes ? `${request.reachWithinMinutes} minutes` : 'Standard dispatch'}
            </span>
          </div>
        </div>

        {/* Timestamps */}
        <div className="pt-4 border-t border-white/10 flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs text-white/60">
          <div>
            Created: {request.createdAt ? new Date(request.createdAt).toLocaleString() : '—'}
          </div>
          <div>
            Expires: {request.expiresAt ? new Date(request.expiresAt).toLocaleString() : '—'}
          </div>
        </div>
      </div>

      {/* Clinical Notes Section */}
      {request.notes && (
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-2">
          <div className="flex items-center gap-2">
            <FileText className="w-4 h-4 text-gold" />
            <h2 className="text-sm font-semibold text-white">Clinical &amp; Transfusion Notes</h2>
          </div>
          <p className="text-xs text-white/80 leading-relaxed bg-white/5 p-3 rounded-2xl">
            {request.notes}
          </p>
        </div>
      )}

      {/* Donor Responses & Dispatch Waves Table */}
      <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
        <div className="flex items-center gap-2">
          <Users className="w-5 h-5 text-teal" />
          <h2 className="text-base font-semibold text-white">
            Broadcast Dispatches &amp; Donor Responses ({request.responses?.length || 0})
          </h2>
        </div>

        {!request.responses || request.responses.length === 0 ? (
          <p className="text-xs text-white/50 py-2">No donor response records logged for this broadcast.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-white/5 border-b border-white/10 text-white/50 uppercase tracking-wider">
                <tr>
                  <th className="px-4 py-2.5">Donor</th>
                  <th className="px-4 py-2.5">Blood Group</th>
                  <th className="px-4 py-2.5">Response Status</th>
                  <th className="px-4 py-2.5">Responded At</th>
                  <th className="px-4 py-2.5">Reach Deadline</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {request.responses.map(resp => {
                  const isAccepted = resp.status === 'ACCEPTED';
                  const isConfirmed = resp.status === 'CONFIRMED_DONATED';
                  const isNoShow = resp.status === 'NO_SHOW';

                  return (
                    <tr key={resp.responseId} className="hover:bg-white/5">
                      <td className="px-4 py-3 font-medium text-white">
                        {resp.donorId ? (
                          <Link to={`/admin/donors/${resp.donorId}`} className="text-gold hover:underline">
                            {resp.donorMaskedName}
                          </Link>
                        ) : (
                          resp.donorMaskedName
                        )}
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        {formatBloodGroup(resp.donorBloodGroup)}
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        <span className={`px-2 py-0.5 rounded-full font-semibold ${
                          isConfirmed
                            ? 'bg-teal/20 text-teal'
                            : isAccepted
                            ? 'bg-gold/20 text-gold'
                            : isNoShow
                            ? 'bg-crimson/20 text-crimson'
                            : 'bg-white/10 text-white/60'
                        }`}>
                          {resp.status?.replace(/_/g, ' ')}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-white/60 whitespace-nowrap">
                        {resp.responseTime ? new Date(resp.responseTime).toLocaleTimeString() : '—'}
                      </td>
                      <td className="px-4 py-3 text-white/60 whitespace-nowrap">
                        {resp.reachDeadline ? new Date(resp.reachDeadline).toLocaleTimeString() : '—'}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Cancel Request Modal */}
      {showCancelModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
          <div className="glass max-w-md w-full p-6 rounded-3xl border border-crimson/30 space-y-4">
            <h3 className="text-base font-bold text-white">Cancel Blood Request</h3>
            <p className="text-xs text-white/70">
              Cancelling this request will immediately release all notified and committed donors, and mark the emergency broadcast as CANCELLED.
            </p>
            <form onSubmit={handleCancelSubmit} className="space-y-4">
              <textarea
                required
                rows={3}
                value={cancelReason}
                onChange={(e) => setCancelReason(e.target.value)}
                placeholder="State administrative or clinical cancellation reason..."
                className="w-full input-primary p-3 rounded-xl text-xs"
              />
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowCancelModal(false)}
                  className="btn-secondary text-xs px-4 py-2 rounded-xl"
                >
                  Return
                </button>
                <button
                  type="submit"
                  disabled={actionLoading}
                  className="btn-primary bg-crimson hover:bg-crimson/80 text-xs px-4 py-2 rounded-xl"
                >
                  Confirm Cancellation
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
