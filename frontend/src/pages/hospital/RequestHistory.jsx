import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Building2, PlusCircle, Clock, ArrowRight } from 'lucide-react';
import { requests } from '../../lib/api';
import { bloodGroupDisplay, timeUntil } from '../../lib/utils';
import { formatDate, labelFor } from '../../lib/format';

export const RequestHistory = () => {
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState('ALL');

  useEffect(() => {
    loadHistory();
  }, []);

  const loadHistory = async () => {
    try {
      setLoading(true);
      const data = await requests.getMine();
      setHistory(Array.isArray(data) ? data : []);
    } catch (err) {
      setHistory([]);
    } finally {
      setLoading(false);
    }
  };

  const filteredHistory = history.filter(req => {
    if (statusFilter === 'ALL') return true;
    if (statusFilter === 'OPEN') return req.status === 'OPEN' || req.status === 'PARTIALLY_FILLED';
    if (statusFilter === 'FILLED') return req.status === 'FILLED' || req.status === 'FULFILLED';
    if (statusFilter === 'EXPIRED') return req.status === 'EXPIRED';
    if (statusFilter === 'CANCELLED') return req.status === 'CANCELLED';
    return true;
  });

  const filterTabs = [
    { id: 'ALL', label: 'All Requests', count: history.length },
    { id: 'OPEN', label: 'Open', count: history.filter(r => r.status === 'OPEN' || r.status === 'PARTIALLY_FILLED').length },
    { id: 'FILLED', label: 'Filled', count: history.filter(r => r.status === 'FILLED' || r.status === 'FULFILLED').length },
    { id: 'EXPIRED', label: 'Expired', count: history.filter(r => r.status === 'EXPIRED').length },
  ];

  if (loading) {
    return (
      <div className="p-4 md:p-6 max-w-5xl mx-auto space-y-4">
        <div className="skeleton h-10 w-48 rounded-2xl" />
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3].map(i => <div key={i} className="skeleton h-20 rounded-2xl" />)}
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-5xl mx-auto space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Request History</h1>
          <p className="text-sm text-white/60 mt-1">
            Track and audit all blood requests submitted by your facility.
          </p>
        </div>
        <Link
          to="/hospital/create"
          className="btn-primary inline-flex items-center gap-2 px-4 py-2.5 rounded-2xl text-sm font-semibold"
        >
          <PlusCircle className="w-4 h-4" />
          New Blood Request
        </Link>
      </div>

      {/* Filter Tabs */}
      {history.length > 0 && (
        <div className="flex bg-white/5 border border-white/10 rounded-2xl p-1 gap-1 overflow-x-auto">
          {filterTabs.map(tab => (
            <button
              key={tab.id}
              onClick={() => setStatusFilter(tab.id)}
              className={`px-3.5 py-1.5 rounded-xl text-xs font-medium whitespace-nowrap transition-all ${
                statusFilter === tab.id
                  ? 'bg-gold text-midnight shadow-sm'
                  : 'text-white/60 hover:text-white'
              }`}
            >
              {tab.label} ({tab.count})
            </button>
          ))}
        </div>
      )}

      {/* List / Empty State */}
      {filteredHistory.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center border border-white/10 max-w-md mx-auto">
          <div className="w-14 h-14 rounded-full bg-crimson/10 border border-crimson/20 flex items-center justify-center mx-auto mb-4">
            <Building2 className="w-7 h-7 text-crimson" />
          </div>
          <h3 className="text-lg font-bold text-white mb-1">
            {history.length === 0 ? 'No requests created yet' : 'No requests match this filter'}
          </h3>
          <p className="text-sm text-white/60 mb-6">
            {history.length === 0
              ? 'When your medical staff posts urgent blood requests, they will appear here with live tracking.'
              : 'Try selecting a different status filter above to view all past requests.'}
          </p>
          {history.length === 0 && (
            <Link
              to="/hospital/create"
              className="btn-primary inline-flex items-center gap-2 px-5 py-2.5 rounded-2xl text-sm font-semibold"
            >
              Create First Request
              <ArrowRight className="w-4 h-4" />
            </Link>
          )}
        </div>
      ) : (
        <div className="space-y-4">
          {filteredHistory.map(req => {
            const isFilled = req.status === 'FILLED' || req.status === 'FULFILLED';
            const isExpired = req.status === 'EXPIRED';
            const isOpen = req.status === 'OPEN' || req.status === 'PARTIALLY_FILLED';

            return (
              <motion.div
                key={req.id}
                initial={{ opacity: 0, y: 10 }}
                animate={{ opacity: 1, y: 0 }}
                className="glass p-6 rounded-3xl border border-white/10 hover:border-white/20 transition-all flex flex-col md:flex-row items-start md:items-center justify-between gap-4"
              >
                <div className="flex items-center gap-4">
                  <div className="w-12 h-12 rounded-2xl bg-crimson/20 border border-crimson/30 flex items-center justify-center text-crimson font-bold text-sm flex-shrink-0">
                    {bloodGroupDisplay(req.bloodGroupNeeded || req.bloodGroup)}
                  </div>
                  <div>
                    <div className="flex items-center gap-2.5">
                      <p className="font-bold text-base text-white">
                        {req.unitsAccepted ?? 0} / {req.unitsNeeded} units accepted
                      </p>
                      <span className={`text-[11px] px-2 py-0.5 rounded-full font-medium ${
                        req.urgency === 'CRITICAL' ? 'bg-crimson/20 text-crimson' : 'bg-gold/20 text-gold'
                      }`}>
                        {labelFor(req.urgency)}
                      </span>
                    </div>
                    <p className="text-xs text-white/60 mt-1">
                      Component: {labelFor(req.component || 'WHOLE_BLOOD')} • Radius: {req.currentRadiusKm ?? 5} km • Created {formatDate(req.createdAt)}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-4 self-end md:self-center">
                  <div className="text-right">
                    <span className={`px-3 py-1 rounded-full text-xs font-semibold ${
                      isFilled
                        ? 'bg-teal/20 text-teal border border-teal/30'
                        : isExpired
                        ? 'bg-white/10 text-white/50 border border-white/10'
                        : 'bg-gold/20 text-gold border border-gold/30'
                    }`}>
                      {labelFor(req.status)}
                    </span>
                    {req.expiresAt && isOpen && (
                      <p className="text-xs text-white/50 mt-1 flex items-center gap-1 justify-end">
                        <Clock className="w-3 h-3" />
                        {timeUntil(req.expiresAt)}
                      </p>
                    )}
                  </div>

                  <Link
                    to={`/hospital/requests/${req.id}`}
                    className="p-2.5 rounded-xl glass hover:bg-white/10 text-white/70 hover:text-white transition-colors"
                    title="View Request Tracker"
                  >
                    <ArrowRight className="w-4 h-4" />
                  </Link>
                </div>
              </motion.div>
            );
          })}
        </div>
      )}
    </div>
  );
};
