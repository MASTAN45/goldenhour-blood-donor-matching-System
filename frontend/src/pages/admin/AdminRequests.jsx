import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity, Search, Filter, Eye, ChevronLeft, ChevronRight,
  Droplet, AlertTriangle, Clock, Building2, CheckCircle2
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { EcgPulseBadge } from '../../motion';

export const AdminRequests = () => {
  const [requests, setRequests] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [status, setStatus] = useState('ALL');
  const [urgency, setUrgency] = useState('ALL');
  const [bloodGroup, setBloodGroup] = useState('ALL');
  const [loading, setLoading] = useState(true);

  const toast = useToast();

  const loadRequests = async () => {
    setLoading(true);
    try {
      const res = await admin.getRequests({
        status: status !== 'ALL' ? status : undefined,
        urgency: urgency !== 'ALL' ? urgency : undefined,
        bloodGroup: bloodGroup !== 'ALL' ? bloodGroup : undefined,
        page,
        size: 15
      });

      if (res && res.content) {
        setRequests(res.content);
        setTotalPages(res.totalPages || 1);
        setTotalElements(res.totalElements || 0);
      } else if (Array.isArray(res)) {
        setRequests(res);
        setTotalPages(1);
        setTotalElements(res.length);
      } else {
        setRequests([]);
      }
    } catch (err) {
      toast(err.message || 'Failed to load blood requests', 'error');
      setRequests([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadRequests();
  }, [status, urgency, bloodGroup, page]);

  const bloodGroups = ['ALL', 'A_POSITIVE', 'A_NEGATIVE', 'B_POSITIVE', 'B_NEGATIVE', 'AB_POSITIVE', 'AB_NEGATIVE', 'O_POSITIVE', 'O_NEGATIVE'];
  const statuses = [
    { key: 'ALL', label: 'All Statuses' },
    { key: 'OPEN', label: 'Open' },
    { key: 'PARTIALLY_FILLED', label: 'Partially Filled' },
    { key: 'FILLED', label: 'Filled' },
    { key: 'FULFILLED', label: 'Fulfilled' },
    { key: 'EXPIRED', label: 'Expired' },
    { key: 'CANCELLED', label: 'Cancelled' }
  ];

  const formatBloodGroup = (bg) => {
    if (!bg) return '—';
    return bg.replace('_POSITIVE', '+').replace('_NEGATIVE', '-');
  };

  return (
    <div className="space-y-6 max-w-7xl">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-white">Blood Requests Dispatch</h1>
          <p className="text-sm text-white/60 mt-1">
            Monitor emergency broadcasts, donor commitments, and hospital fulfillment status.
          </p>
        </div>
        <div className="text-xs text-white/50">
          Showing {requests.length} of {totalElements} broadcast requests
        </div>
      </div>

      {/* Filter Toolbar */}
      <div className="grid grid-cols-1 sm:grid-cols-3 md:grid-cols-12 gap-3">
        <div className="md:col-span-4">
          <label className="text-[11px] text-white/50 uppercase tracking-wider block mb-1">Status</label>
          <select
            value={status}
            onChange={(e) => { setStatus(e.target.value); setPage(0); }}
            className="w-full glass px-3 py-2 rounded-2xl text-xs text-white focus:outline-none focus:ring-1 focus:ring-gold"
          >
            {statuses.map(st => (
              <option key={st.key} value={st.key} className="bg-midnight text-white">
                {st.label}
              </option>
            ))}
          </select>
        </div>

        <div className="md:col-span-4">
          <label className="text-[11px] text-white/50 uppercase tracking-wider block mb-1">Urgency Level</label>
          <select
            value={urgency}
            onChange={(e) => { setUrgency(e.target.value); setPage(0); }}
            className="w-full glass px-3 py-2 rounded-2xl text-xs text-white focus:outline-none focus:ring-1 focus:ring-gold"
          >
            <option value="ALL" className="bg-midnight text-white">All Urgencies</option>
            <option value="CRITICAL" className="bg-midnight text-white">Critical Emergency</option>
            <option value="URGENT" className="bg-midnight text-white">Urgent</option>
            <option value="NORMAL" className="bg-midnight text-white">Standard Clinical</option>
          </select>
        </div>

        <div className="md:col-span-4">
          <label className="text-[11px] text-white/50 uppercase tracking-wider block mb-1">Blood Group</label>
          <select
            value={bloodGroup}
            onChange={(e) => { setBloodGroup(e.target.value); setPage(0); }}
            className="w-full glass px-3 py-2 rounded-2xl text-xs text-white focus:outline-none focus:ring-1 focus:ring-gold"
          >
            {bloodGroups.map(bg => (
              <option key={bg} value={bg} className="bg-midnight text-white">
                {bg === 'ALL' ? 'All Blood Groups' : formatBloodGroup(bg)}
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* Requests Table */}
      {loading ? (
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="skeleton h-16 rounded-2xl" />
          ))}
        </div>
      ) : requests.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center border border-white/10 max-w-md mx-auto">
          <Activity className="w-10 h-10 text-white/40 mx-auto mb-3" />
          <h3 className="text-base font-bold text-white mb-1">No requests found</h3>
          <p className="text-xs text-white/60">
            No blood requests match the active filter criteria.
          </p>
        </div>
      ) : (
        <div className="glass rounded-3xl border border-white/10 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-white/5 border-b border-white/10 text-xs text-white/50 uppercase tracking-wider">
                <tr>
                  <th className="px-5 py-3.5">ID / Facility</th>
                  <th className="px-5 py-3.5">Blood Needed</th>
                  <th className="px-5 py-3.5">Units (Filled / Req)</th>
                  <th className="px-5 py-3.5">Urgency</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5">Created</th>
                  <th className="px-5 py-3.5 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {requests.map((r) => {
                  const isCritical = r.urgency === 'CRITICAL';
                  const isUrgent = r.urgency === 'URGENT';
                  const isOpen = r.status === 'OPEN';
                  const isFilled = r.status === 'FILLED' || r.status === 'FULFILLED';
                  const isCancelled = r.status === 'CANCELLED';

                  return (
                    <tr key={r.id} className="hover:bg-white/5 transition-colors">
                      <td className="px-5 py-4">
                        <Link
                          to={`/admin/requests/${r.id}`}
                          className="font-semibold text-white hover:text-gold transition-colors block"
                        >
                          #{r.id} &bull; {r.hospitalName}
                        </Link>
                        <span className="text-[11px] text-white/50">
                          {r.hospitalCity} &bull; Patient: {r.patientNameMasked}
                        </span>
                      </td>
                      <td className="px-5 py-4 whitespace-nowrap">
                        <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-crimson/20 text-crimson inline-flex items-center gap-1">
                          <Droplet className="w-3 h-3 fill-crimson" />
                          {formatBloodGroup(r.bloodGroupNeeded)}
                        </span>
                        <span className="text-[11px] text-white/50 block mt-0.5">
                          {r.component?.replace(/_/g, ' ')}
                        </span>
                      </td>
                      <td className="px-5 py-4 text-xs font-mono text-white/80 whitespace-nowrap">
                        <span className="text-white font-bold">{r.unitsAccepted}</span> / {r.unitsNeeded} units
                      </td>
                      <td className="px-5 py-4 whitespace-nowrap">
                        <span className={`text-xs px-2.5 py-1 rounded-full font-semibold inline-flex items-center gap-1 ${
                          isCritical
                            ? 'bg-crimson/20 text-crimson'
                            : isUrgent
                            ? 'bg-gold/20 text-gold'
                            : 'bg-teal/20 text-teal'
                        }`}>
                          {isCritical && <EcgPulseBadge />}
                          {r.urgency}
                        </span>
                      </td>
                      <td className="px-5 py-4 whitespace-nowrap">
                        <span className={`text-xs px-2.5 py-1 rounded-full font-semibold ${
                          isOpen
                            ? 'bg-teal/20 text-teal'
                            : isFilled
                            ? 'bg-green-500/20 text-green-300'
                            : isCancelled
                            ? 'bg-white/10 text-white/50'
                            : 'bg-gold/20 text-gold'
                        }`}>
                          {r.status?.replace(/_/g, ' ')}
                        </span>
                      </td>
                      <td className="px-5 py-4 text-xs text-white/60 whitespace-nowrap">
                        {r.createdAt ? new Date(r.createdAt).toLocaleDateString() : '—'}
                      </td>
                      <td className="px-5 py-4 text-right whitespace-nowrap">
                        <Link
                          to={`/admin/requests/${r.id}`}
                          className="btn-secondary text-xs px-3 py-1.5 rounded-xl inline-flex items-center gap-1"
                        >
                          <Eye className="w-3.5 h-3.5" />
                          Inspect
                        </Link>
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
    </div>
  );
};
