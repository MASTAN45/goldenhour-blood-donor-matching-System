import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { History, Award, HeartHandshake, Calendar, Droplet, ArrowRight } from 'lucide-react';
import { motion } from 'framer-motion';
import { donor } from '../../lib/api';
import { bloodGroupDisplay } from '../../lib/utils';
import { formatDate, formatDateTime, labelFor } from '../../lib/format';
import { getListItemVariants, useReducedMotionSafe } from '../../motion';

const STATUS_CHIP = {
  ACCEPTED: 'bg-teal/20 text-teal border-teal/40',
  CONFIRMED_DONATED: 'bg-green-500/20 text-green-400 border-green-500/40',
  DECLINED: 'bg-white/10 text-white/50 border-white/20',
  WITHDRAWN: 'bg-gold/20 text-gold border-gold/40',
  NO_SHOW: 'bg-crimson/20 text-crimson border-crimson/40',
  TIMEOUT: 'bg-gold/20 text-gold border-gold/40',
  AUTO_CLOSED: 'bg-white/10 text-white/50 border-white/20',
  NOTIFIED: 'bg-blue-500/20 text-blue-400 border-blue-500/40'
};

export const DonorHistory = () => {
  const [tab, setTab] = useState('all'); // 'all', 'donations', 'responses'
  const [loading, setLoading] = useState(true);
  const [donations, setDonations] = useState([]);
  const [responses, setResponses] = useState([]);
  const reduced = useReducedMotionSafe();

  useEffect(() => {
    loadHistoryData();
  }, []);

  const loadHistoryData = async () => {
    try {
      setLoading(true);
      const [donationsData, responsesData] = await Promise.all([
        donor.getDonations().catch(() => []),
        donor.getMyResponses().catch(() => []),
      ]);
      setDonations(Array.isArray(donationsData) ? donationsData : []);
      setResponses(Array.isArray(responsesData) ? responsesData : []);
    } finally {
      setLoading(false);
    }
  };

  const hasAny = donations.length > 0 || responses.length > 0;

  if (loading) {
    return (
      <div className="p-4 md:p-6 max-w-4xl mx-auto space-y-4">
        <div className="skeleton h-10 w-48 rounded-2xl" />
        <div className="glass p-6 rounded-3xl space-y-3">
          {[1, 2, 3].map(i => <div key={i} className="skeleton h-16 rounded-2xl" />)}
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-4xl mx-auto space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Donation History</h1>
          <p className="text-sm text-white/60 mt-1">
            Confirmed donations and your emergency response history
          </p>
        </div>

        {/* Tab filters */}
        {hasAny && (
          <div className="flex bg-white/5 border border-white/10 rounded-2xl p-1 gap-1">
            <button
              type="button"
              onClick={() => setTab('all')}
              className={`px-3 py-1.5 rounded-xl text-xs font-medium transition-colors ${
                tab === 'all' ? 'bg-gold text-midnight font-bold' : 'text-white/60 hover:text-white'
              }`}
            >
              All ({donations.length + responses.length})
            </button>
            <button
              type="button"
              onClick={() => setTab('donations')}
              className={`px-3 py-1.5 rounded-xl text-xs font-medium transition-colors ${
                tab === 'donations' ? 'bg-gold text-midnight font-bold' : 'text-white/60 hover:text-white'
              }`}
            >
              Confirmed Donations ({donations.length})
            </button>
            <button
              type="button"
              onClick={() => setTab('responses')}
              className={`px-3 py-1.5 rounded-xl text-xs font-medium transition-colors ${
                tab === 'responses' ? 'bg-gold text-midnight font-bold' : 'text-white/60 hover:text-white'
              }`}
            >
              Responses ({responses.length})
            </button>
          </div>
        )}
      </div>

      {/* Empty State */}
      {!hasAny ? (
        <div className="glass p-12 rounded-3xl text-center max-w-lg mx-auto border border-white/10">
          <div className="w-16 h-16 rounded-full bg-crimson/10 border border-crimson/20 flex items-center justify-center mx-auto mb-4">
            <History className="w-8 h-8 text-crimson" />
          </div>
          <h2 className="text-xl font-bold text-white mb-2">No donation history yet</h2>
          <p className="text-sm text-white/60 mb-6 leading-relaxed">
            When you respond to urgent blood requests and donate at verified partner hospitals, your completed donations will appear here.
          </p>
          <Link
            to="/donor/eligibility"
            className="btn-primary inline-flex items-center gap-2 px-6 py-2.5 rounded-2xl text-sm font-semibold"
          >
            Check Your Eligibility
            <ArrowRight className="w-4 h-4" />
          </Link>
        </div>
      ) : (
        <div className="space-y-4">
          {/* Confirmed Donations Section */}
          {(tab === 'all' || tab === 'donations') && donations.length > 0 && (
            <div className="space-y-3">
              <h2 className="text-sm font-semibold uppercase tracking-wider text-teal flex items-center gap-2">
                <Award className="w-4 h-4" />
                Confirmed Donations ({donations.length})
              </h2>
              {donations.map((item, idx) => {
                const vars = getListItemVariants(idx, reduced);
                return (
                <motion.div
                  key={item.id || idx}
                  initial={vars.initial}
                  animate={vars.animate}
                  className="glass p-5 rounded-2xl border border-teal/20 flex items-center justify-between hover:bg-white/5 transition-colors"
                >
                  <div className="flex items-center gap-4">
                    <div className="w-10 h-10 rounded-full bg-teal/20 flex items-center justify-center text-teal flex-shrink-0">
                      <Droplet className="w-5 h-5 fill-teal text-teal" />
                    </div>
                    <div>
                      <p className="text-base font-semibold text-white">{item.hospitalName || 'Verified Hospital'}</p>
                      <div className="flex items-center gap-3 text-xs text-white/60 mt-0.5">
                        <span className="flex items-center gap-1">
                          <Calendar className="w-3.5 h-3.5" />
                          {item.donatedAt ? formatDate(item.donatedAt) : 'Recent'}
                        </span>
                        {item.notes && (
                          <>
                            <span>•</span>
                            <span>{item.notes}</span>
                          </>
                        )}
                      </div>
                    </div>
                  </div>
                  <div className="text-right">
                    <span className="text-sm font-bold text-teal bg-teal/10 px-3 py-1 rounded-full border border-teal/30">
                      {item.units || 1} unit(s)
                    </span>
                  </div>
                </motion.div>
                );
              })}
            </div>
          )}

          {/* Past Responses Section */}
          {(tab === 'all' || tab === 'responses') && responses.length > 0 && (
            <div className="space-y-3 pt-2">
              <h2 className="text-sm font-semibold uppercase tracking-wider text-gold flex items-center gap-2">
                <HeartHandshake className="w-4 h-4" />
                Blood Request Responses ({responses.length})
              </h2>
              {responses.map((resp, idx) => {
                const statusClass = STATUS_CHIP[resp.status] || 'bg-white/10 text-white/70 border-white/20';
                const vars = getListItemVariants(idx, reduced);
                return (
                  <motion.div
                    key={resp.responseId || resp.requestId || idx}
                    initial={vars.initial}
                    animate={vars.animate}
                    className="glass p-5 rounded-2xl border border-white/10 flex items-center justify-between hover:bg-white/5 transition-colors"
                  >
                    <div className="flex items-center gap-4">
                      <div className="w-10 h-10 rounded-full bg-gold/20 flex items-center justify-center text-gold font-bold text-xs flex-shrink-0">
                        {bloodGroupDisplay(resp.bloodGroupNeeded || resp.bloodGroup)}
                      </div>
                      <div>
                        <p className="text-base font-semibold text-white">
                          {resp.hospitalName || 'Hospital Blood Request'}
                        </p>
                        <div className="flex items-center gap-2 text-xs text-white/60 mt-0.5">
                          <span>Urgency: {labelFor(resp.urgency || 'URGENT')}</span>
                          {resp.respondedAt && (
                            <>
                              <span>•</span>
                              <span>{formatDateTime(resp.respondedAt)}</span>
                            </>
                          )}
                        </div>
                      </div>
                    </div>
                    <div className="text-right">
                      <span className={`text-xs px-2.5 py-1 rounded-full font-medium border ${statusClass}`}>
                        {labelFor(resp.status || 'NOTIFIED')}
                      </span>
                    </div>
                  </motion.div>
                );
              })}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
