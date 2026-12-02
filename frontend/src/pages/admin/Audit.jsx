import { useState, useEffect } from 'react';
import { Shield, RefreshCw, Filter } from 'lucide-react';
import { admin } from '../../lib/api';

export const AdminAudit = () => {
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState('');

  useEffect(() => {
    loadLogs();
  }, []);

  const loadLogs = async () => {
    try {
      setLoading(true);
      const data = await admin.getAuditLogs();
      setLogs(Array.isArray(data) ? data : []);
    } catch (err) {
      setLogs([]);
    } finally {
      setLoading(false);
    }
  };

  const filteredLogs = logs.filter(log => {
    if (!filter) return true;
    const term = filter.toLowerCase();
    return (
      (log.action && log.action.toLowerCase().includes(term)) ||
      (log.entity && log.entity.toLowerCase().includes(term)) ||
      (log.actorEmail && log.actorEmail.toLowerCase().includes(term)) ||
      (log.detailsJson && log.detailsJson.toLowerCase().includes(term))
    );
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Audit Logs</h1>
          <p className="text-sm text-white/60 mt-1">
            Tamper-evident trail of hospital verifications, rejections, security events, and administrative overrides.
          </p>
        </div>
        <button
          onClick={loadLogs}
          disabled={loading}
          className="btn-secondary flex items-center gap-2 text-sm px-4 py-2 rounded-2xl"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {/* Search Filter */}
      <div className="glass p-4 rounded-2xl border border-white/10 flex items-center gap-3">
        <Filter className="w-4 h-4 text-white/40 flex-shrink-0" />
        <input
          type="text"
          placeholder="Filter by action, admin email, entity or reason..."
          value={filter}
          onChange={(e) => setFilter(e.target.value)}
          className="w-full bg-transparent border-none text-sm text-white placeholder-white/40 focus:outline-none"
        />
        {filter && (
          <button
            onClick={() => setFilter('')}
            className="text-xs text-white/50 hover:text-white"
          >
            Clear
          </button>
        )}
      </div>

      {/* Logs Table / List */}
      {loading ? (
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3, 4, 5].map(i => <div key={i} className="skeleton h-14 rounded-xl" />)}
        </div>
      ) : filteredLogs.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center border border-white/10 max-w-md mx-auto">
          <Shield className="w-10 h-10 text-white/40 mx-auto mb-3" />
          <h3 className="text-lg font-bold text-white mb-1">No audit records found</h3>
          <p className="text-sm text-white/60">
            {logs.length === 0
              ? 'Admin actions such as hospital verification and security changes will appear here.'
              : 'No audit records match the entered search filter.'}
          </p>
        </div>
      ) : (
        <div className="glass rounded-3xl border border-white/10 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-white/5 border-b border-white/10 text-xs text-white/50 uppercase tracking-wider">
                <tr>
                  <th className="px-5 py-3.5">Timestamp</th>
                  <th className="px-5 py-3.5">Admin Actor</th>
                  <th className="px-5 py-3.5">Action</th>
                  <th className="px-5 py-3.5">Target Entity</th>
                  <th className="px-5 py-3.5">Details</th>
                  <th className="px-5 py-3.5">IP Address</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {filteredLogs.map(log => {
                  const isVerified = log.action === 'HOSPITAL_VERIFIED';
                  const isRejected = log.action === 'HOSPITAL_REJECTED';

                  return (
                    <tr key={log.id} className="hover:bg-white/5 transition-colors">
                      <td className="px-5 py-3.5 text-xs text-white/60 whitespace-nowrap">
                        {log.createdAt ? new Date(log.createdAt).toLocaleString() : '—'}
                      </td>
                      <td className="px-5 py-3.5 text-xs font-medium text-white whitespace-nowrap">
                        {log.actorEmail || 'System'}
                      </td>
                      <td className="px-5 py-3.5 whitespace-nowrap">
                        <span className={`text-xs px-2.5 py-1 rounded-full font-semibold ${
                          isVerified
                            ? 'bg-teal/20 text-teal'
                            : isRejected
                            ? 'bg-crimson/20 text-crimson'
                            : 'bg-gold/20 text-gold'
                        }`}>
                          {log.action}
                        </span>
                      </td>
                      <td className="px-5 py-3.5 text-xs text-white/80 whitespace-nowrap">
                        {log.entity} #{log.entityId}
                      </td>
                      <td className="px-5 py-3.5 text-xs text-white/70 max-w-xs truncate" title={log.detailsJson}>
                        {log.detailsJson || '—'}
                      </td>
                      <td className="px-5 py-3.5 text-xs text-white/40 whitespace-nowrap">
                        {log.ipAddress || '—'}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};
