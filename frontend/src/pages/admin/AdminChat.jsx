import { useState, useEffect, useCallback } from 'react';
import { MessageCircle, CheckCircle, ThumbsUp, ThumbsDown, ChevronLeft, ChevronRight, Cpu, AlertCircle } from 'lucide-react';
import { admin } from '../../lib/api';

export const AdminChat = () => {
  const [questions, setQuestions] = useState([]);
  const [stats, setStats] = useState(null);
  const [health, setHealth] = useState(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      const [qRes, sRes, hRes] = await Promise.all([
        admin.chatUnanswered(page),
        admin.chatStats(),
        admin.chatHealth().catch(() => null),
      ]);
      setQuestions(qRes.content || []);
      setTotalPages(qRes.totalPages || 0);
      setStats(sRes);
      setHealth(hRes);
    } catch (e) {
      // silent
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const handleResolve = async (id) => {
    try {
      await admin.chatResolve(id);
      setQuestions((prev) => prev.filter((q) => q.id !== id));
    } catch { /* ignore */ }
  };

  return (
    <div className="max-w-4xl mx-auto space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-white">Jaanu — Unanswered Questions</h1>
        <p className="text-white/50 text-sm mt-1">
          Questions Jaanu could not answer. Add answers to the FAQ, then mark as resolved.
        </p>
      </div>

      {/* Stats */}
      {stats && (
        <div className="grid grid-cols-3 gap-4">
          <div className="glass rounded-2xl p-4 border border-white/10">
            <div className="text-2xl font-bold text-white">{stats.unansweredCount}</div>
            <div className="text-xs text-white/50 mt-1">Unanswered</div>
          </div>
          <div className="glass rounded-2xl p-4 border border-white/10">
            <div className="flex items-center gap-2">
              <ThumbsUp className="w-4 h-4 text-emerald-400" />
              <span className="text-2xl font-bold text-white">{stats.helpfulCount}</span>
            </div>
            <div className="text-xs text-white/50 mt-1">Helpful</div>
          </div>
          <div className="glass rounded-2xl p-4 border border-white/10">
            <div className="flex items-center gap-2">
              <ThumbsDown className="w-4 h-4 text-red-400" />
              <span className="text-2xl font-bold text-white">{stats.notHelpfulCount}</span>
            </div>
            <div className="text-xs text-white/50 mt-1">Not Helpful</div>
          </div>
        </div>
      )}

      {/* AI Health */}
      {health && (
        <div className="glass rounded-2xl p-4 border border-white/10">
          <div className="flex items-center gap-2 mb-3">
            <Cpu className="w-4 h-4 text-white/60" />
            <h3 className="text-sm font-semibold text-white">Gemini AI Fallback</h3>
          </div>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3 text-sm">
            <div>
              <div className="text-white/50 text-xs">Status</div>
              <div className={`font-medium ${health.aiEnabled ? 'text-emerald-400' : 'text-white/40'}`}>
                {health.aiEnabled ? 'ON' : 'OFF'}
              </div>
            </div>
            <div>
              <div className="text-white/50 text-xs">Model</div>
              <div className="text-white/80 font-mono text-xs">{health.model || '—'}</div>
            </div>
            <div>
              <div className="text-white/50 text-xs">Reachable</div>
              <div className={health.reachable ? 'text-emerald-400' : 'text-red-400'}>
                {health.reachable ? 'Yes' : 'No'}
              </div>
            </div>
            <div>
              <div className="text-white/50 text-xs">Calls today</div>
              <div className="text-white/80">{health.callsToday} / {health.dailyCap}</div>
            </div>
          </div>
          {health.lastError && (
            <div className="mt-2 flex items-start gap-1.5 text-xs text-amber-400/80">
              <AlertCircle className="w-3.5 h-3.5 mt-0.5 flex-shrink-0" />
              <span>{health.lastError}</span>
            </div>
          )}
        </div>
      )}

      {/* Table */}
      <div className="glass rounded-2xl border border-white/10 overflow-hidden">
        {loading ? (
          <div className="p-8 text-center text-white/40">Loading…</div>
        ) : questions.length === 0 ? (
          <div className="p-8 text-center text-white/40 space-y-2">
            <MessageCircle className="w-8 h-8 mx-auto text-white/20" />
            <p>No unanswered questions right now.</p>
          </div>
        ) : (
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-white/10 text-white/50 text-xs uppercase tracking-wider">
                <th className="text-left px-4 py-3 font-medium">Question</th>
                <th className="text-left px-4 py-3 font-medium w-24">Role</th>
                <th className="text-left px-4 py-3 font-medium w-36">Date</th>
                <th className="px-4 py-3 font-medium w-24" />
              </tr>
            </thead>
            <tbody>
              {questions.map((q) => (
                <tr key={q.id} className="border-b border-white/5 hover:bg-white/5 transition-colors">
                  <td className="px-4 py-3 text-white/80">{q.question}</td>
                  <td className="px-4 py-3">
                    <span className="text-xs px-2 py-0.5 rounded-full bg-white/10 text-white/60">
                      {q.userRole}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-white/40 text-xs">
                    {q.createdAt ? new Date(q.createdAt).toLocaleDateString() : '—'}
                  </td>
                  <td className="px-4 py-3">
                    <button
                      onClick={() => handleResolve(q.id)}
                      className="inline-flex items-center gap-1 text-xs px-2.5 py-1 rounded-lg
                        bg-emerald-500/10 text-emerald-400 hover:bg-emerald-500/20 transition-colors"
                      title="Mark as added to FAQ"
                    >
                      <CheckCircle className="w-3.5 h-3.5" />
                      Resolve
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}

        {/* Pagination */}
        {totalPages > 1 && (
          <div className="flex items-center justify-between px-4 py-3 border-t border-white/10">
            <button
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              disabled={page === 0}
              className="flex items-center gap-1 text-xs text-white/50 hover:text-white disabled:opacity-30 transition-colors"
            >
              <ChevronLeft className="w-4 h-4" /> Previous
            </button>
            <span className="text-xs text-white/40">
              Page {page + 1} of {totalPages}
            </span>
            <button
              onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
              disabled={page >= totalPages - 1}
              className="flex items-center gap-1 text-xs text-white/50 hover:text-white disabled:opacity-30 transition-colors"
            >
              Next <ChevronRight className="w-4 h-4" />
            </button>
          </div>
        )}
      </div>
    </div>
  );
};
