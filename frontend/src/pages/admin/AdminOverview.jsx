import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import {
  Users, Building2, Clock, CheckCircle2,
  TrendingUp, Award, ShieldAlert, AlertTriangle,
  RefreshCw, ArrowRight, Download, Activity, FileSpreadsheet
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { AdminStepUpModal } from '../../components/AdminStepUpModal';
import { CountUpNumber, getListItemVariants, useReducedMotionSafe } from '../../motion';

export const AdminOverview = () => {
  const [stats, setStats] = useState(null);
  const [recentLogs, setRecentLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [stepUpState, setStepUpState] = useState({ open: false, retry: null });
  const toast = useToast();
  const reduced = useReducedMotionSafe();

  const loadData = async () => {
    try {
      setError(null);
      const [s, logs] = await Promise.all([
        admin.getStats(),
        admin.getAuditLogs().catch(() => [])
      ]);
      setStats(s);
      setRecentLogs(Array.isArray(logs) ? logs.slice(0, 5) : []);
    } catch (err) {
      setError(err.message || 'Failed to load overview data');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
    const interval = setInterval(loadData, 30000);
    return () => clearInterval(interval);
  }, []);

  const handleExport = async (type) => {
    try {
      await admin.exportCsv(type);
      toast(`Exported ${type} CSV`, 'success');
    } catch (err) {
      if (err?.message?.includes('STEP_UP_REQUIRED') || err?.status === 403) {
        setStepUpState({
          open: true,
          retry: async () => {
            await admin.exportCsv(type);
            toast(`Exported ${type} CSV`, 'success');
          },
        });
      } else {
        toast(`Failed to export ${type} CSV`, 'error');
      }
    }
  };

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="skeleton h-12 w-64 rounded-2xl" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          {[1, 2, 3, 4, 5, 6].map(i => (
            <div key={i} className="glass p-6 rounded-3xl motion-safe:animate-pulse space-y-3">
              <div className="h-6 w-32 bg-white/10 rounded" />
              <div className="h-10 w-24 bg-white/10 rounded" />
              <div className="h-4 w-40 bg-white/10 rounded" />
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="glass p-12 rounded-4xl text-center max-w-xl mx-auto space-y-4">
        <AlertTriangle className="w-12 h-12 text-crimson mx-auto" />
        <h2 className="text-xl font-bold text-white">System Data Unavailable</h2>
        <p className="text-sm text-white/60">{error}</p>
        <button
          onClick={() => { setLoading(true); loadData(); }}
          className="btn-primary inline-flex items-center gap-2 px-6 py-2.5 rounded-2xl text-sm"
        >
          <RefreshCw className="w-4 h-4" />
          Retry
        </button>
      </div>
    );
  }

  const statCards = [
    {
      label: 'Total Registered Donors',
      numericValue: stats?.donors || 0,
      suffix: '',
      sub: `${stats?.activeDonors || 0} active & eligible`,
      icon: Users,
      color: 'teal'
    },
    {
      label: 'Partner Hospitals',
      numericValue: stats?.hospitals || 0,
      suffix: '',
      sub: `${stats?.pendingHospitals || 0} pending review`,
      icon: Building2,
      color: 'gold'
    },
    {
      label: 'Open Blood Requests',
      numericValue: stats?.openRequests || 0,
      suffix: '',
      sub: 'Currently broadcasting in radius',
      icon: Activity,
      color: 'crimson'
    },
    {
      label: 'Fulfillment Rate',
      numericValue: stats?.fulfillmentRatePercent || 0,
      suffix: '%',
      sub: `${stats?.filledRequests || 0} of ${stats?.totalRequests || 0} requests filled`,
      icon: TrendingUp,
      color: 'teal'
    },
    {
      label: '30-Day Completed Donations',
      numericValue: stats?.donations30Days || 0,
      suffix: '',
      sub: 'Verified clinical donations',
      icon: Award,
      color: 'gold'
    },
    {
      label: 'Pending Hospital Verifications',
      numericValue: stats?.pendingHospitals || 0,
      suffix: '',
      sub: stats?.pendingHospitals > 0 ? 'Requires immediate administrator action' : 'Queue up to date',
      icon: Clock,
      color: stats?.pendingHospitals > 0 ? 'crimson' : 'teal'
    }
  ];

  return (
    <div className="space-y-8 max-w-7xl">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-white">Admin Overview</h1>
          <p className="text-sm text-white/60 mt-1">
            Real-time monitoring of blood requests, donor availability, and hospital registrations.
          </p>
        </div>
        <div className="flex items-center gap-3 flex-wrap">
          <div className="relative group">
            <button
              type="button"
              className="btn-secondary flex items-center gap-2 text-sm px-4 py-2.5 rounded-2xl"
            >
              <Download className="w-4 h-4" />
              <span>Export CSV</span>
            </button>
            <div className="absolute right-0 mt-2 w-48 glass rounded-2xl border border-white/15 p-1 hidden group-hover:block z-20 shadow-xl">
              <button
                type="button"
                onClick={() => handleExport('hospitals')}
                className="w-full text-left px-3 py-2 text-xs rounded-xl hover:bg-white/10 text-white/90"
              >
                Hospitals Directory
              </button>
              <button
                type="button"
                onClick={() => handleExport('donors')}
                className="w-full text-left px-3 py-2 text-xs rounded-xl hover:bg-white/10 text-white/90"
              >
                Donors (Masked PII)
              </button>
              <button
                type="button"
                onClick={() => handleExport('requests')}
                className="w-full text-left px-3 py-2 text-xs rounded-xl hover:bg-white/10 text-white/90"
              >
                Blood Requests
              </button>
            </div>
          </div>

          <button
            type="button"
            onClick={() => { setLoading(true); loadData(); }}
            className="btn-secondary flex items-center gap-2 text-sm px-4 py-2.5 rounded-2xl"
            aria-label="Refresh metrics"
          >
            <RefreshCw className="w-4 h-4" />
            <span>Refresh</span>
          </button>
        </div>
      </div>

      {/* Pending Hospitals Alert Banner */}
      {stats?.pendingHospitals > 0 && (
        <div className="glass p-5 rounded-3xl border border-gold/30 bg-gold/10 flex items-start sm:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-gold/20 flex items-center justify-center text-gold flex-shrink-0">
              <Clock className="w-5 h-5" />
            </div>
            <div>
              <p className="text-sm font-semibold text-white">
                {stats.pendingHospitals} {stats.pendingHospitals === 1 ? 'hospital is' : 'hospitals are'} waiting for credential verification
              </p>
              <p className="text-xs text-white/70 mt-0.5">
                Review clinical registration details, licenses, and authorized contacts before activating request privileges.
              </p>
            </div>
          </div>
          <Link
            to="/admin/hospitals?status=PENDING"
            className="btn-primary text-xs px-4 py-2 rounded-xl flex items-center gap-1.5 whitespace-nowrap flex-shrink-0"
          >
            Review Queue
            <ArrowRight className="w-3.5 h-3.5" />
          </Link>
        </div>
      )}

      {/* 6 Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
        {statCards.map((card, i) => {
          const itemVars = getListItemVariants(i, reduced);
          return (
            <motion.div
              key={card.label}
              initial={itemVars.initial}
              animate={itemVars.animate}
              className="glass p-6 rounded-3xl border border-white/10 hover:border-white/20 transition-colors flex flex-col justify-between"
            >
              <div className="flex items-center justify-between mb-4">
                <span className="text-xs uppercase tracking-wider text-white/50 font-medium">
                  {card.label}
                </span>
                <div className={`p-2.5 rounded-2xl bg-${card.color}/15 text-${card.color}`}>
                  <card.icon className="w-5 h-5" />
                </div>
              </div>
              <div>
                <p className="text-3xl font-bold font-sora text-white">
                  <CountUpNumber value={card.numericValue} suffix={card.suffix} />
                </p>
                <p className="text-xs text-white/60 mt-1">{card.sub}</p>
              </div>
            </motion.div>
          );
        })}
      </div>

      {/* Quick Navigation Cards */}
      <div className="space-y-3">
        <h2 className="text-lg font-semibold text-white">Operational Modules</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <Link
            to="/admin/hospitals"
            className="glass p-5 rounded-2xl border border-white/10 hover:border-white/25 transition-all group flex items-center justify-between"
          >
            <div className="flex items-center gap-3">
              <Building2 className="w-5 h-5 text-teal" />
              <div>
                <p className="text-sm font-semibold text-white group-hover:text-gold transition-colors">
                  Hospitals
                </p>
                <p className="text-xs text-white/50">Verification & directory</p>
              </div>
            </div>
            <ArrowRight className="w-4 h-4 text-white/40 group-hover:translate-x-1 group-hover:text-white transition-all" />
          </Link>

          <Link
            to="/admin/donors"
            className="glass p-5 rounded-2xl border border-white/10 hover:border-white/25 transition-all group flex items-center justify-between"
          >
            <div className="flex items-center gap-3">
              <Users className="w-5 h-5 text-crimson" />
              <div>
                <p className="text-sm font-semibold text-white group-hover:text-gold transition-colors">
                  Donors
                </p>
                <p className="text-xs text-white/50">Roster & eligibility</p>
              </div>
            </div>
            <ArrowRight className="w-4 h-4 text-white/40 group-hover:translate-x-1 group-hover:text-white transition-all" />
          </Link>

          <Link
            to="/admin/requests"
            className="glass p-5 rounded-2xl border border-white/10 hover:border-white/25 transition-all group flex items-center justify-between"
          >
            <div className="flex items-center gap-3">
              <Activity className="w-5 h-5 text-gold" />
              <div>
                <p className="text-sm font-semibold text-white group-hover:text-gold transition-colors">
                  Blood Requests
                </p>
                <p className="text-xs text-white/50">Active & history</p>
              </div>
            </div>
            <ArrowRight className="w-4 h-4 text-white/40 group-hover:translate-x-1 group-hover:text-white transition-all" />
          </Link>

          <Link
            to="/admin/audit"
            className="glass p-5 rounded-2xl border border-white/10 hover:border-white/25 transition-all group flex items-center justify-between"
          >
            <div className="flex items-center gap-3">
              <ShieldAlert className="w-5 h-5 text-teal" />
              <div>
                <p className="text-sm font-semibold text-white group-hover:text-gold transition-colors">
                  Audit Logs
                </p>
                <p className="text-xs text-white/50">Tamper-evident records</p>
              </div>
            </div>
            <ArrowRight className="w-4 h-4 text-white/40 group-hover:translate-x-1 group-hover:text-white transition-all" />
          </Link>
        </div>
      </div>

      {/* Recent Activity Section */}
      <div className="glass rounded-3xl border border-white/10 p-6 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-5 h-5 text-gold" />
            <h2 className="text-base font-semibold text-white">Recent Security & Administrative Events</h2>
          </div>
          <Link
            to="/admin/audit"
            className="text-xs text-gold hover:underline flex items-center gap-1 font-medium"
          >
            View all audit records
            <ArrowRight className="w-3.5 h-3.5" />
          </Link>
        </div>

        {recentLogs.length === 0 ? (
          <p className="text-xs text-white/50 py-4">No recent administrative events recorded.</p>
        ) : (
          <div className="divide-y divide-white/5">
            {recentLogs.map((log) => (
              <div key={log.id} className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs">
                <div className="flex items-center gap-2.5">
                  <span className={`px-2 py-0.5 rounded-full font-semibold ${
                    log.action?.includes('VERIFIED')
                      ? 'bg-teal/20 text-teal'
                      : log.action?.includes('REJECTED') || log.action?.includes('SUSPENDED')
                      ? 'bg-crimson/20 text-crimson'
                      : 'bg-gold/20 text-gold'
                  }`}>
                    {log.action}
                  </span>
                  <span className="text-white/80 font-medium">
                    {log.entity} #{log.entityId}
                  </span>
                  {log.detailsJson && (
                    <span className="text-white/50 truncate max-w-xs" title={log.detailsJson}>
                      {log.detailsJson}
                    </span>
                  )}
                </div>
                <div className="flex items-center gap-3 text-white/40">
                  <span>{log.actorEmail || 'System'}</span>
                  <span>{log.createdAt ? new Date(log.createdAt).toLocaleString() : ''}</span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
      <AdminStepUpModal
        open={stepUpState.open}
        title="Confirm Password for CSV Export"
        description="Exporting platform records requires admin password confirmation."
        onClose={() => setStepUpState({ open: false, retry: null })}
        onConfirmed={async () => {
          const retry = stepUpState.retry;
          setStepUpState({ open: false, retry: null });
          if (retry) {
            try {
              await retry();
            } catch (e) {
              toast(e.message || 'Export failed after confirmation', 'error');
            }
          }
        }}
      />
    </div>
  );
};
