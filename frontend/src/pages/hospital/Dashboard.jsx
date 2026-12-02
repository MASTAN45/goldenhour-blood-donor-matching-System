import { useState, useEffect } from 'react';
import { motion } from 'framer-motion';
import { useNavigate } from 'react-router-dom';
import { PlusCircle, Clock, CheckCircle, AlertCircle, RefreshCw } from 'lucide-react';
import { requests } from '../../lib/api';
import { bloodGroupDisplay, timeUntil } from '../../lib/utils';
import { getUrgencyStyle } from '../../lib/theme';
import { CountUpNumber, EcgPulseBadge, getListItemVariants, useReducedMotionSafe } from '../../motion';

export const HospitalDashboard = () => {
  const [myRequests, setMyRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const navigate = useNavigate();
  const reduced = useReducedMotionSafe();

  useEffect(() => {
    loadRequests();
  }, []);

  const loadRequests = async () => {
    try {
      setError(null);
      const data = await requests.getMine();
      setMyRequests(data);
      setLoading(false);
    } catch (err) {
      setError(err);
      setLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="skeleton w-64 h-12" />
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {[1, 2, 3].map((i) => (
            <div key={i} className="skeleton h-32" />
          ))}
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="glass p-12 rounded-4xl text-center">
        <AlertCircle className="w-16 h-16 text-crimson mx-auto mb-4" />
        <h2 className="text-2xl font-bold mb-2">Error Loading Dashboard</h2>
        <p className="text-white/80 mb-6">{error.message}</p>
        <button onClick={loadRequests} className="btn-primary flex items-center gap-2 mx-auto">
          <RefreshCw className="w-5 h-5" />
          Retry
        </button>
      </div>
    );
  }

  const openCount = myRequests.filter((r) => r.status === 'OPEN').length;
  const filledCount = myRequests.filter((r) => r.status === 'FILLED').length;
  const statCards = [
    { label: 'Active Requests', value: openCount, icon: Clock, color: 'text-gold' },
    { label: 'Filled Requests', value: filledCount, icon: CheckCircle, color: 'text-teal' },
    { label: 'Total Requests', value: myRequests.length, icon: CheckCircle, color: 'text-crimson' },
  ];

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-4xl font-bold mb-2">Hospital Dashboard</h1>
          <p className="text-white/60">Manage your blood requests</p>
        </div>
        <button onClick={() => navigate('/hospital/create')} className="btn-primary flex items-center gap-2">
          <PlusCircle className="w-5 h-5" />
          New Request
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        {statCards.map((card, i) => {
          const itemVars = getListItemVariants(i, reduced);
          return (
            <motion.div
              key={card.label}
              initial={itemVars.initial}
              animate={itemVars.animate}
              className="glass p-6 rounded-3xl"
            >
              <div className="flex items-center gap-3 mb-3">
                <card.icon className={`w-6 h-6 ${card.color}`} />
                <span className="text-white/60">{card.label}</span>
              </div>
              <p className="text-4xl font-bold font-sora">
                <CountUpNumber value={card.value} />
              </p>
            </motion.div>
          );
        })}
      </div>

      <div>
        <h2 className="text-2xl font-bold mb-4">Recent Requests</h2>
        {myRequests.length === 0 ? (
          <div className="glass p-12 rounded-3xl text-center">
            <p className="text-white/60 mb-4">No requests yet</p>
            <button onClick={() => navigate('/hospital/create')} className="btn-primary">
              Create Your First Request
            </button>
          </div>
        ) : (
          <div className="space-y-4">
            {myRequests.slice(0, 5).map((req, idx) => {
              const reqStyle = getUrgencyStyle(req.urgency);
              const itemVars = getListItemVariants(idx, reduced);
              return (
                <motion.div
                  key={req.id}
                  initial={itemVars.initial}
                  animate={itemVars.animate}
                  className={`glass p-6 rounded-3xl border ${reqStyle.border}`}
                >
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-4">
                      <div
                        className={`w-12 h-12 rounded-full ${reqStyle.gradientSubtle} flex items-center justify-center font-bold`}
                      >
                        {bloodGroupDisplay(req.bloodGroup)}
                      </div>
                      <div>
                        <p className="font-bold">
                          {req.unitsAccepted}/{req.unitsNeeded} units
                        </p>
                        <p className="text-sm text-white/60 inline-flex items-center gap-1.5">
                          {req.urgency === 'CRITICAL' && <EcgPulseBadge />}
                          <span>
                            {req.urgency} • {timeUntil(req.expiresAt)}
                          </span>
                        </p>
                      </div>
                    </div>
                    <span
                      className={`px-4 py-2 rounded-full text-xs font-semibold ${
                        req.status === 'FILLED' ? 'bg-teal/20 text-teal' : 'bg-gold/20 text-gold'
                      }`}
                    >
                      {req.status}
                    </span>
                  </div>
                </motion.div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};
