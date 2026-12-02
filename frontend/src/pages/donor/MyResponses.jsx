import { useState, useEffect } from 'react';
import { motion } from 'framer-motion';
import { CheckCircle, XCircle, Clock, HeartHandshake, UserX, Ban } from 'lucide-react';
import { donor } from '../../lib/api';
import { bloodGroupDisplay, formatDistance } from '../../lib/utils';
import { formatDateTime, labelFor } from '../../lib/format';
import { SPRINGS, DURATIONS, getListItemVariants, useReducedMotionSafe } from '../../motion';

const STATUS_CONFIG = {
  ACCEPTED: { label: 'Committed', bg: 'bg-teal/20 text-teal border-teal/40', icon: CheckCircle },
  CONFIRMED_DONATED: { label: 'Donated', bg: 'bg-green-500/20 text-green-400 border-green-500/40', icon: HeartHandshake },
  DECLINED: { label: 'Declined', bg: 'bg-white/10 text-white/50 border-white/20', icon: XCircle },
  WITHDRAWN: { label: 'Withdrawn', bg: 'bg-gold/20 text-gold border-gold/40', icon: Ban },
  NO_SHOW: { label: 'No Show', bg: 'bg-crimson/20 text-crimson border-crimson/40', icon: UserX },
  TIMEOUT: { label: 'Timed Out', bg: 'bg-gold/20 text-gold border-gold/40', icon: Clock },
  AUTO_CLOSED: { label: 'Filled by others', bg: 'bg-white/10 text-white/50 border-white/20', icon: Clock },
  NOTIFIED: { label: 'Alerted', bg: 'bg-blue-500/20 text-blue-400 border-blue-500/40', icon: Clock }
};

export const MyResponses = () => {
  const [responses, setResponses] = useState([]);
  const [filter, setFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const reduced = useReducedMotionSafe();

  useEffect(() => {
    loadResponses();
  }, []);

  const loadResponses = async () => {
    try {
      setLoading(true);
      const data = await donor.getMyResponses();
      setResponses(Array.isArray(data) ? data : []);
    } catch {
      setResponses([]);
    } finally {
      setLoading(false);
    }
  };

  const filteredResponses = responses.filter((r) => {
    if (filter === 'ALL') return true;
    if (filter === 'COMMITTED') return r.status === 'ACCEPTED';
    if (filter === 'DONATED') return r.status === 'CONFIRMED_DONATED';
    if (filter === 'OTHER') return r.status !== 'ACCEPTED' && r.status !== 'CONFIRMED_DONATED';
    return true;
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">My Responses</h1>
          <p className="text-sm text-white/60 mt-1">Complete history of your emergency blood request responses</p>
        </div>

        {responses.length > 0 && (
          <div className="flex bg-white/5 border border-white/10 rounded-2xl p-1 gap-1">
            {['ALL', 'COMMITTED', 'DONATED', 'OTHER'].map((f) => (
              <button
                key={f}
                type="button"
                onClick={() => setFilter(f)}
                className={`relative px-3 py-1.5 rounded-xl text-xs font-medium transition-colors ${
                  filter === f ? 'text-midnight font-bold' : 'text-white/60 hover:text-white'
                }`}
              >
                {filter === f && (
                  <motion.span
                    layoutId={reduced ? undefined : 'gh-responses-tab-pill'}
                    transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
                    className="absolute inset-0 rounded-xl bg-gold -z-10"
                  />
                )}
                {labelFor(f)}
              </button>
            ))}
          </div>
        )}
      </div>

      {loading ? (
        <div className="space-y-3">
          {[1, 2, 3].map((i) => (
            <div key={i} className="glass p-6 rounded-3xl skeleton h-24" />
          ))}
        </div>
      ) : filteredResponses.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center">
          <p className="text-white/60">No responses recorded for this filter.</p>
        </div>
      ) : (
        <div className="space-y-3">
          {filteredResponses.map((r, idx) => {
            const config = STATUS_CONFIG[r.status] || {
              label: labelFor(r.status),
              bg: 'bg-white/10 text-white/60 border-white/20',
              icon: Clock
            };
            const Icon = config.icon;
            const itemVars = getListItemVariants(idx, reduced);

            return (
              <motion.div
                key={r.responseId || r.requestId}
                initial={itemVars.initial}
                animate={itemVars.animate}
                className="glass p-5 rounded-3xl border border-white/5 hover:border-white/15 transition-colors"
              >
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                  <div className="flex items-center gap-4">
                    <div className="w-12 h-12 rounded-2xl bg-crimson/20 border border-crimson/30 flex items-center justify-center font-bold text-sm text-crimson flex-shrink-0">
                      {bloodGroupDisplay(r.bloodGroup)}
                    </div>
                    <div>
                      <h3 className="font-semibold text-base">{r.hospitalName}</h3>
                      <div className="flex flex-wrap items-center gap-2 text-xs text-white/60 mt-0.5">
                        {r.distanceKm != null && <span>{formatDistance(r.distanceKm)} away</span>}
                        {r.urgency && <span>• Urgency: {labelFor(r.urgency)}</span>}
                        {r.respondedAt && <span>• {formatDateTime(r.respondedAt)}</span>}
                      </div>
                    </div>
                  </div>

                  <div className="flex items-center gap-2 self-start sm:self-center">
                    <span className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-xs font-semibold ${config.bg}`}>
                      <Icon className="w-3.5 h-3.5" />
                      {config.label}
                    </span>
                  </div>
                </div>
              </motion.div>
            );
          })}
        </div>
      )}
    </div>
  );
};
