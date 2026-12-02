import { useState, useEffect } from 'react';
import { motion } from 'framer-motion';
import { Building2, Users, Clock, CheckCircle, AlertTriangle, RefreshCw } from 'lucide-react';
import { admin } from '../lib/api';
import { usePolling } from '../hooks/usePolling';
import { HospitalCard } from '../components/admin/HospitalCard';

export const AdminConsole = () => {
  const [stats, setStats] = useState(null);
  const [hospitals, setHospitals] = useState([]);
  const [activeTab, setActiveTab] = useState('PENDING');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [search, setSearch] = useState('');

  const loadData = async () => {
    try {
      setError(null);
      const [s, h] = await Promise.all([
        admin.getStats(),
        admin.getHospitals(activeTab)
      ]);
      setStats(s);
      setHospitals(h);
      setLoading(false);
    } catch (err) {
      setLoading(false);
      setError({ status: err.status, message: err.message });
    }
  };

  useEffect(() => {
    setLoading(true);
    loadData();
  }, [activeTab]);

  usePolling(loadData, 15000, !error && !loading);

  useEffect(() => {
    const onFocus = () => !error && !loading && loadData();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [error, loading]);

  const filteredHospitals = hospitals.filter(h =>
    h.name?.toLowerCase().includes(search.toLowerCase()) ||
    h.registrationNo?.toLowerCase().includes(search.toLowerCase()) ||
    h.email?.toLowerCase().includes(search.toLowerCase())
  );

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-6">
          {[1, 2, 3, 4].map(i => (
            <div key={i} className="glass p-6 rounded-3xl motion-safe:animate-pulse">
              <div className="h-12 bg-white/10 rounded mb-3"></div>
              <div className="h-8 bg-white/10 rounded"></div>
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="glass p-12 rounded-4xl text-center">
        <AlertTriangle className="w-16 h-16 text-crimson mx-auto mb-4" />
        <h2 className="text-2xl font-bold mb-2">Error Loading Admin Console</h2>
        <p className="text-white/60 mb-1">Status: {error.status}</p>
        <p className="text-white/80 mb-6">{error.message}</p>
        <button onClick={() => { setLoading(true); loadData(); }} className="btn-primary flex items-center gap-2 mx-auto">
          <RefreshCw className="w-5 h-5" />
          Retry
        </button>
      </div>
    );
  }

  if (!stats) {
    return (
      <div className="glass p-12 rounded-4xl text-center">
        <p className="text-white/60">No data available</p>
      </div>
    );
  }

  const statCards = [
    { label: 'Total Donors', value: stats.donors || 0, icon: Users, color: 'crimson' },
    { label: 'Total Hospitals', value: stats.hospitals || 0, icon: Building2, color: 'teal' },
    { label: 'Pending Verification', value: stats.pendingHospitals || 0, icon: Clock, color: 'gold' },
    { label: 'Open Requests', value: stats.openRequests || 0, icon: CheckCircle, color: 'magenta' }
  ];

  const tabs = [
    { key: 'PENDING', label: 'Pending', count: stats.pendingHospitals || 0 },
    { key: 'VERIFIED', label: 'Verified', count: (stats.hospitals || 0) - (stats.pendingHospitals || 0) },
    { key: 'REJECTED', label: 'Rejected', count: 0 }
  ];

  const emptyMessages = {
    PENDING: 'No hospitals are waiting for approval. You are all caught up.',
    VERIFIED: 'No verified hospitals yet.',
    REJECTED: 'No rejected hospitals.'
  };

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-4xl font-bold mb-2">Admin Overview</h1>
        <p className="text-white/60">Manage hospital verifications and monitor system</p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-4 gap-6">
        {statCards.map((card, i) => (
          <motion.div
            key={card.label}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: i * 0.1 }}
            className="glass p-6 rounded-3xl"
          >
            <div className="flex items-center gap-3 mb-3">
              <div className={`p-3 rounded-full bg-${card.color}/20`}>
                <card.icon className={`w-6 h-6 text-${card.color}`} />
              </div>
              <span className="text-white/60 text-sm">{card.label}</span>
            </div>
            <p className="text-4xl font-bold font-sora">{card.value}</p>
          </motion.div>
        ))}
      </div>

      <div className="glass p-6 rounded-4xl">
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4 mb-6">
          <div className="flex gap-2 flex-wrap">
            {tabs.map((tab) => (
              <button
                key={tab.key}
                onClick={() => setActiveTab(tab.key)}
                className={`px-6 py-3 rounded-2xl font-semibold transition-all ${
                  activeTab === tab.key ? 'bg-gold text-midnight' : 'hover:bg-white/10'
                }`}
              >
                {tab.label} ({tab.count})
              </button>
            ))}
          </div>
          <input
            type="search"
            placeholder="Search..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="glass px-4 py-2 rounded-2xl w-full md:w-64"
          />
        </div>

        <div className="space-y-4">
          {filteredHospitals.length === 0 ? (
            <div className="text-center py-12 text-white/60">
              {search ? 'No hospitals match your search.' : emptyMessages[activeTab]}
            </div>
          ) : (
            filteredHospitals.map((h) => (
              <HospitalCard key={h.id} hospital={h} onUpdate={loadData} />
            ))
          )}
        </div>
      </div>
    </div>
  );
};