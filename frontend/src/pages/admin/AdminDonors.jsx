import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import {
  Users, Search, Filter, Eye, ChevronLeft, ChevronRight,
  ShieldAlert, Droplet, CheckCircle2, Clock
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';

export const AdminDonors = () => {
  const [donors, setDonors] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [bloodGroup, setBloodGroup] = useState('ALL');
  const [status, setStatus] = useState('ALL');
  const [city, setCity] = useState('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);

  const toast = useToast();

  const loadDonors = async () => {
    setLoading(true);
    try {
      const res = await admin.getDonors({
        bloodGroup: bloodGroup !== 'ALL' ? bloodGroup : undefined,
        status: status !== 'ALL' ? status : undefined,
        city: city || undefined,
        search: search || undefined,
        page,
        size: 15
      });

      if (res && res.content) {
        setDonors(res.content);
        setTotalPages(res.totalPages || 1);
        setTotalElements(res.totalElements || 0);
      } else if (Array.isArray(res)) {
        setDonors(res);
        setTotalPages(1);
        setTotalElements(res.length);
      } else {
        setDonors([]);
      }
    } catch (err) {
      toast(err.message || 'Failed to load donors list', 'error');
      setDonors([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDonors();
  }, [bloodGroup, status, page]);

  const handleFilterSubmit = (e) => {
    e.preventDefault();
    setPage(0);
    loadDonors();
  };

  const bloodGroups = ['ALL', 'A_POSITIVE', 'A_NEGATIVE', 'B_POSITIVE', 'B_NEGATIVE', 'AB_POSITIVE', 'AB_NEGATIVE', 'O_POSITIVE', 'O_NEGATIVE'];
  const statuses = [
    { key: 'ALL', label: 'All Statuses' },
    { key: 'AVAILABLE', label: 'Available' },
    { key: 'COOLDOWN', label: 'Cooldown' },
    { key: 'UNAVAILABLE', label: 'Unavailable' },
    { key: 'HEALTH_DECLARATION_PENDING', label: 'Health Pending' },
    { key: 'SUSPENDED', label: 'Suspended' }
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
          <h1 className="text-3xl font-bold tracking-tight text-white">Donor Roster</h1>
          <p className="text-sm text-white/60 mt-1">
            Browse registered voluntary donors. Contact details are masked by default to protect donor privacy.
          </p>
        </div>
        <div className="text-xs text-white/50">
          Showing {donors.length} of {totalElements} donors
        </div>
      </div>

      {/* Filter Toolbar */}
      <form onSubmit={handleFilterSubmit} className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-12 gap-3">
        <div className="md:col-span-3">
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

        <div className="md:col-span-3">
          <label className="text-[11px] text-white/50 uppercase tracking-wider block mb-1">Availability</label>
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

        <div className="md:col-span-3">
          <label className="text-[11px] text-white/50 uppercase tracking-wider block mb-1">City Filter</label>
          <input
            type="text"
            placeholder="e.g. Ongole..."
            value={city}
            onChange={(e) => setCity(e.target.value)}
            className="w-full glass px-3 py-2 rounded-2xl text-xs text-white placeholder-white/40 focus:outline-none focus:ring-1 focus:ring-gold"
          />
        </div>

        <div className="md:col-span-3 flex items-end gap-2">
          <button
            type="submit"
            className="w-full btn-primary text-xs py-2 rounded-2xl font-semibold flex items-center justify-center gap-1"
          >
            <Filter className="w-3.5 h-3.5" />
            Apply Filters
          </button>
          {(city || search || bloodGroup !== 'ALL' || status !== 'ALL') && (
            <button
              type="button"
              onClick={() => { setCity(''); setSearch(''); setBloodGroup('ALL'); setStatus('ALL'); setPage(0); }}
              className="btn-secondary text-xs px-3 py-2 rounded-2xl"
              title="Reset filters"
            >
              Reset
            </button>
          )}
        </div>
      </form>

      {/* Donors Table */}
      {loading ? (
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="skeleton h-16 rounded-2xl" />
          ))}
        </div>
      ) : donors.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center border border-white/10 max-w-md mx-auto">
          <Users className="w-10 h-10 text-white/40 mx-auto mb-3" />
          <h3 className="text-base font-bold text-white mb-1">No donors found</h3>
          <p className="text-xs text-white/60">
            No donors match the selected filters.
          </p>
        </div>
      ) : (
        <div className="glass rounded-3xl border border-white/10 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-white/5 border-b border-white/10 text-xs text-white/50 uppercase tracking-wider">
                <tr>
                  <th className="px-5 py-3.5">Donor</th>
                  <th className="px-5 py-3.5">Blood Group</th>
                  <th className="px-5 py-3.5">Gender</th>
                  <th className="px-5 py-3.5">City</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5">Reliability</th>
                  <th className="px-5 py-3.5">Donations</th>
                  <th className="px-5 py-3.5 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {donors.map((d) => {
                  const isAvailable = d.status === 'AVAILABLE';
                  const isCooldown = d.status === 'COOLDOWN';
                  const isSuspended = d.status === 'SUSPENDED';

                  return (
                    <tr key={d.id} className="hover:bg-white/5 transition-colors">
                      <td className="px-5 py-4">
                        <Link
                          to={`/admin/donors/${d.id}`}
                          className="font-semibold text-white hover:text-gold transition-colors block"
                        >
                          {d.fullNameMasked}
                        </Link>
                        <span className="text-[11px] font-mono text-white/40">
                          {d.maskedPhone || '******'}
                        </span>
                      </td>
                      <td className="px-5 py-4 whitespace-nowrap">
                        <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-crimson/20 text-crimson inline-flex items-center gap-1">
                          <Droplet className="w-3 h-3 fill-crimson" />
                          {formatBloodGroup(d.bloodGroup)}
                        </span>
                      </td>
                      <td className="px-5 py-4 text-xs text-white/70 whitespace-nowrap">
                        {d.gender || '—'}
                      </td>
                      <td className="px-5 py-4 text-xs text-white/80 whitespace-nowrap">
                        {d.city || '—'}
                      </td>
                      <td className="px-5 py-4 whitespace-nowrap">
                        <span className={`text-xs px-2.5 py-1 rounded-full font-semibold ${
                          isAvailable
                            ? 'bg-teal/20 text-teal'
                            : isCooldown
                            ? 'bg-gold/20 text-gold'
                            : isSuspended
                            ? 'bg-purple-500/20 text-purple-300'
                            : 'bg-white/10 text-white/60'
                        }`}>
                          {d.status?.replace(/_/g, ' ')}
                        </span>
                      </td>
                      <td className="px-5 py-4 text-xs font-mono text-white/80 whitespace-nowrap">
                        {d.reliabilityScore ?? 100}%
                      </td>
                      <td className="px-5 py-4 text-xs font-mono text-white/80 whitespace-nowrap">
                        {d.totalDonations ?? 0}
                      </td>
                      <td className="px-5 py-4 text-right whitespace-nowrap">
                        <Link
                          to={`/admin/donors/${d.id}`}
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
