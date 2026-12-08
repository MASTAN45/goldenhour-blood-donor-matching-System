import { useState, useEffect, useCallback } from 'react';
import { 
  MessageCircle, 
  CheckCircle, 
  ThumbsUp, 
  ThumbsDown, 
  ChevronLeft, 
  ChevronRight, 
  Cpu, 
  AlertCircle,
  RefreshCw,
  TrendingUp,
  Activity,
  Clock,
  Zap,
  BarChart3,
  Settings,
  Power,
  CheckSquare,
  XSquare
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from 'recharts';

export const AdminChat = () => {
  const toast = useToast();
  const [questions, setQuestions] = useState([]);
  const [stats, setStats] = useState(null);
  const [health, setHealth] = useState(null);
  const [aiStatus, setAiStatus] = useState(null);
  const [usageToday, setUsageToday] = useState(null);
  const [usageHistory, setUsageHistory] = useState([]);
  const [settings, setSettings] = useState(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadingSettings, setLoadingSettings] = useState(false);
  const [historyDays, setHistoryDays] = useState(30);
  const [showSettings, setShowSettings] = useState(false);
  const [settingsForm, setSettingsForm] = useState({
    aiEnabled: false,
    faqEnabled: false,
    dailyTokenLimit: 50000
  });
  const [confirmingReset, setConfirmingReset] = useState(false);
  const [resetting, setResetting] = useState(false);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      const [qRes, sRes, hRes, aiStatusRes, usageTodayRes, historyRes] = await Promise.all([
        admin.chatUnanswered(page).catch(() => ({ content: [], totalPages: 0 })),
        admin.chatStats().catch(() => null),
        admin.chatHealth().catch(() => null),
        admin.getAiStatus().catch(() => null),
        admin.getAiUsageToday().catch(() => null),
        admin.getAiUsageHistory(historyDays).catch(() => [])
      ]);
      setQuestions(qRes.content || []);
      setTotalPages(qRes.totalPages || 0);
      setStats(sRes);
      setHealth(hRes);
      setAiStatus(aiStatusRes);
      setUsageToday(usageTodayRes);
      setUsageHistory(historyRes);
    } catch (e) {
      // silent
    } finally {
      setLoading(false);
    }
  }, [page, historyDays]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const handleResolve = async (id) => {
    try {
      await admin.chatResolve(id);
      setQuestions((prev) => prev.filter((q) => q.id !== id));
      toast('Question marked as resolved', 'success');
    } catch (e) {
      toast(e.message || 'Failed to resolve question', 'error');
    }
  };

  const loadSettings = async () => {
    setLoadingSettings(true);
    try {
      const data = await admin.getAiStatus();
      setSettings(data);
      setSettingsForm({
        aiEnabled: data.aiEnabled,
        faqEnabled: data.faqEnabled,
        dailyTokenLimit: data.dailyTokenLimit
      });
    } catch (e) {
      toast(e.message || 'Failed to load AI settings', 'error');
    } finally {
      setLoadingSettings(false);
    }
  };

  const handleSaveSettings = async () => {
    if (settingsForm.dailyTokenLimit < 1000) {
      toast('Daily token limit must be at least 1,000', 'error');
      return;
    }
    
    setLoadingSettings(true);
    try {
      await admin.updateAiSettings(settingsForm);
      toast('AI settings updated successfully', 'success');
      setShowSettings(false);
      await fetchData();
    } catch (e) {
      toast(e.message || 'Failed to update AI settings', 'error');
    } finally {
      setLoadingSettings(false);
    }
  };

  const handleResetQuota = async () => {
    setResetting(true);
    try {
      await admin.resetAiQuota();
      toast('Daily quota reset successfully', 'success');
      setConfirmingReset(false);
      await fetchData();
    } catch (e) {
      toast(e.message || 'Failed to reset quota', 'error');
    } finally {
      setResetting(false);
    }
  };

  const getStatusColor = (status) => {
    if (!status) return 'white/40';
    switch (status.toUpperCase()) {
      case 'OK':
      case 'NORMAL':
        return 'emerald-400';
      case 'WARNING':
      case 'DEGRADED':
        return 'amber-400';
      case 'QUOTA_EXHAUSTED':
        return 'orange-400';
      case 'MANUALLY_DISABLED':
      case 'UNAVAILABLE':
      case 'UNREACHABLE':
        return 'red-400';
      default:
        return 'white/40';
    }
  };

  const formatNumber = (num) => {
    if (num === null || num === undefined) return '0';
    return num.toLocaleString();
  };

  const formatDate = (dateStr) => {
    if (!dateStr) return '';
    const date = new Date(dateStr);
    return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
  };

  // Transform history data for chart
  const chartData = usageHistory.map(entry => ({
    date: formatDate(entry.date),
    tokens: entry.totalTokens,
    percentage: entry.usagePercentage
  }));

  return (
    <div className="max-w-6xl mx-auto space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-white">Jaanu AI Monitoring</h1>
          <p className="text-white/50 text-sm mt-1">
            Monitor AI token usage, system health, and unanswered questions
          </p>
        </div>
        <button
          onClick={fetchData}
          disabled={loading}
          className="flex items-center gap-2 px-4 py-2 rounded-lg bg-white/5 hover:bg-white/10 
            text-white/70 hover:text-white transition-colors disabled:opacity-50"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {/* Token Usage Dashboard */}
      {usageToday && (
        <div className="glass rounded-2xl p-6 border border-white/10">
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center gap-2">
              <Activity className="w-5 h-5 text-white/60" />
              <h3 className="text-lg font-semibold text-white">Token Usage Today</h3>
            </div>
            <button
              onClick={() => {
                loadSettings();
                setShowSettings(!showSettings);
              }}
              className="flex items-center gap-2 px-3 py-1.5 rounded-lg bg-white/5 hover:bg-white/10 
                text-white/70 hover:text-white transition-colors text-sm"
            >
              <Settings className="w-4 h-4" />
              Settings
            </button>
          </div>

          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-4">
            <div className="bg-white/5 rounded-xl p-4">
              <div className="text-white/50 text-xs mb-1">Tokens Used</div>
              <div className="text-2xl font-bold text-white">{formatNumber(usageToday.totalTokens)}</div>
              <div className="text-white/40 text-xs mt-1">of {formatNumber(usageToday.dailyLimit)}</div>
            </div>
            <div className="bg-white/5 rounded-xl p-4">
              <div className="text-white/50 text-xs mb-1">Remaining</div>
              <div className="text-2xl font-bold text-emerald-400">{formatNumber(usageToday.remainingTokens)}</div>
              <div className="text-white/40 text-xs mt-1">{usageToday.usagePercentage}% used</div>
            </div>
            <div className="bg-white/5 rounded-xl p-4">
              <div className="text-white/50 text-xs mb-1">Requests</div>
              <div className="text-2xl font-bold text-white">{formatNumber(usageToday.totalRequests)}</div>
              <div className="text-emerald-400 text-xs mt-1">{formatNumber(usageToday.successfulRequests)} successful</div>
            </div>
            <div className="bg-white/5 rounded-xl p-4">
              <div className="text-white/50 text-xs mb-1">Status</div>
              <div className={`text-sm font-medium text-${getStatusColor(usageToday.status)}`}>
                {usageToday.status || 'UNKNOWN'}
              </div>
              {usageToday.failedRequests > 0 && (
                <div className="text-red-400 text-xs mt-1">{usageToday.failedRequests} failed</div>
              )}
            </div>
          </div>

          {/* Progress Bar */}
          <div className="mb-4">
            <div className="flex items-center justify-between text-xs text-white/50 mb-2">
              <span>Quota Usage</span>
              <span>{usageToday.usagePercentage}%</span>
            </div>
            <div className="w-full bg-white/10 rounded-full h-3 overflow-hidden">
              <div
                className={`h-full transition-all duration-500 ${
                  usageToday.usagePercentage >= 90
                    ? 'bg-red-500'
                    : usageToday.usagePercentage >= 75
                    ? 'bg-amber-500'
                    : 'bg-emerald-500'
                }`}
                style={{ width: `${Math.min(usageToday.usagePercentage, 100)}%` }}
              />
            </div>
          </div>

          {/* Quota Exhausted Warning */}
          {aiStatus?.quotaExhaustedAt && (
            <div className="flex items-start gap-2 p-3 rounded-lg bg-red-500/10 border border-red-500/20 text-red-400 text-sm">
              <AlertCircle className="w-4 h-4 mt-0.5 flex-shrink-0" />
              <div>
                <div className="font-medium">Quota Exhausted</div>
                <div className="text-xs text-red-400/80 mt-1">
                  Daily token limit reached. AI responses are disabled until the next reset.
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* AI System Status */}
      {aiStatus && (
        <div className="glass rounded-2xl p-6 border border-white/10">
          <div className="flex items-center gap-2 mb-4">
            <Cpu className="w-5 h-5 text-white/60" />
            <h3 className="text-lg font-semibold text-white">AI System Status</h3>
          </div>

          <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
            <div className="flex items-center gap-3 p-3 rounded-lg bg-white/5">
              <Power className={`w-5 h-5 ${aiStatus.aiEnabled ? 'text-emerald-400' : 'text-white/40'}`} />
              <div>
                <div className="text-white/50 text-xs">AI Enabled</div>
                <div className="text-white font-medium text-sm">
                  {aiStatus.aiEnabled ? 'Yes' : 'No'}
                </div>
              </div>
            </div>

            <div className="flex items-center gap-3 p-3 rounded-lg bg-white/5">
              <MessageCircle className={`w-5 h-5 ${aiStatus.faqEnabled ? 'text-emerald-400' : 'text-white/40'}`} />
              <div>
                <div className="text-white/50 text-xs">FAQ Fallback</div>
                <div className="text-white font-medium text-sm">
                  {aiStatus.faqEnabled ? 'Enabled' : 'Disabled'}
                </div>
              </div>
            </div>

            <div className="flex items-center gap-3 p-3 rounded-lg bg-white/5">
              <Activity className={`w-5 h-5 ${aiStatus.proxyReachable ? 'text-emerald-400' : 'text-red-400'}`} />
              <div>
                <div className="text-white/50 text-xs">Proxy Status</div>
                <div className="text-white font-medium text-sm">
                  {aiStatus.proxyReachable ? 'Reachable' : 'Unreachable'}
                </div>
              </div>
            </div>

            <div className="flex items-center gap-3 p-3 rounded-lg bg-white/5">
              <CheckSquare className={`w-5 h-5 ${aiStatus.aiManuallyDisabled ? 'text-red-400' : 'text-emerald-400'}`} />
              <div>
                <div className="text-white/50 text-xs">Manual Override</div>
                <div className="text-white font-medium text-sm">
                  {aiStatus.aiManuallyDisabled ? 'Disabled' : 'Normal'}
                </div>
              </div>
            </div>

            <div className="flex items-center gap-3 p-3 rounded-lg bg-white/5">
              <Zap className="w-5 h-5 text-white/60" />
              <div>
                <div className="text-white/50 text-xs">System Status</div>
                <div className={`font-medium text-sm text-${getStatusColor(aiStatus.currentStatus)}`}>
                  {aiStatus.currentStatus || 'UNKNOWN'}
                </div>
              </div>
            </div>

            <div className="flex items-center gap-3 p-3 rounded-lg bg-white/5">
              <Clock className="w-5 h-5 text-white/60" />
              <div>
                <div className="text-white/50 text-xs">Daily Limit</div>
                <div className="text-white font-medium text-sm">
                  {formatNumber(aiStatus.dailyTokenLimit)}
                </div>
              </div>
            </div>
          </div>

          {aiStatus.lastError && (
            <div className="mt-4 flex items-start gap-2 p-3 rounded-lg bg-amber-500/10 border border-amber-500/20 text-amber-400 text-sm">
              <AlertCircle className="w-4 h-4 mt-0.5 flex-shrink-0" />
              <div>
                <div className="font-medium">Last Error</div>
                <div className="text-xs text-amber-400/80 mt-1">{aiStatus.lastError}</div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Settings Panel */}
      {showSettings && (
        <div className="glass rounded-2xl p-6 border border-white/10">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-lg font-semibold text-white">AI Configuration</h3>
            <button
              onClick={() => setShowSettings(false)}
              className="text-white/50 hover:text-white transition-colors"
            >
              <XSquare className="w-5 h-5" />
            </button>
          </div>

          <div className="space-y-4">
            <div className="flex items-center justify-between p-4 rounded-lg bg-white/5">
              <div>
                <div className="text-white font-medium">Enable AI Responses</div>
                <div className="text-white/50 text-sm">Allow Gemini AI to answer user questions</div>
              </div>
              <button
                onClick={() => setSettingsForm(prev => ({ ...prev, aiEnabled: !prev.aiEnabled }))}
                className={`relative w-12 h-6 rounded-full transition-colors ${
                  settingsForm.aiEnabled ? 'bg-emerald-500' : 'bg-white/20'
                }`}
              >
                <div
                  className={`absolute top-1 w-4 h-4 rounded-full bg-white transition-transform ${
                    settingsForm.aiEnabled ? 'translate-x-7' : 'translate-x-1'
                  }`}
                />
              </button>
            </div>

            <div className="flex items-center justify-between p-4 rounded-lg bg-white/5">
              <div>
                <div className="text-white font-medium">Enable FAQ Fallback</div>
                <div className="text-white/50 text-sm">Use FAQ when AI is unavailable</div>
              </div>
              <button
                onClick={() => setSettingsForm(prev => ({ ...prev, faqEnabled: !prev.faqEnabled }))}
                className={`relative w-12 h-6 rounded-full transition-colors ${
                  settingsForm.faqEnabled ? 'bg-emerald-500' : 'bg-white/20'
                }`}
              >
                <div
                  className={`absolute top-1 w-4 h-4 rounded-full bg-white transition-transform ${
                    settingsForm.faqEnabled ? 'translate-x-7' : 'translate-x-1'
                  }`}
                />
              </button>
            </div>

            <div className="p-4 rounded-lg bg-white/5">
              <label className="block text-white font-medium mb-2">Daily Token Limit</label>
              <input
                type="number"
                value={settingsForm.dailyTokenLimit}
                onChange={(e) => setSettingsForm(prev => ({ ...prev, dailyTokenLimit: parseInt(e.target.value) || 0 }))}
                min="1000"
                step="1000"
                className="w-full px-4 py-2 rounded-lg bg-white/10 border border-white/10 
                  text-white placeholder-white/40 focus:outline-none focus:border-white/30"
              />
              <div className="text-white/50 text-xs mt-1">Minimum: 1,000 tokens</div>
            </div>

            <div className="flex gap-3">
              <button
                onClick={handleSaveSettings}
                disabled={loadingSettings}
                className="flex-1 px-4 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-600 
                  text-white font-medium transition-colors disabled:opacity-50"
              >
                {loadingSettings ? 'Saving...' : 'Save Settings'}
              </button>
              <button
                onClick={() => setShowSettings(false)}
                className="px-4 py-2 rounded-lg bg-white/10 hover:bg-white/20 
                  text-white/70 hover:text-white transition-colors"
              >
                Cancel
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Usage History Chart */}
      {chartData.length > 0 && (
        <div className="glass rounded-2xl p-6 border border-white/10">
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center gap-2">
              <TrendingUp className="w-5 h-5 text-white/60" />
              <h3 className="text-lg font-semibold text-white">Token Usage History</h3>
            </div>
            <select
              value={historyDays}
              onChange={(e) => setHistoryDays(parseInt(e.target.value))}
              className="px-3 py-1.5 rounded-lg bg-white/10 border border-white/10 text-white text-sm
                focus:outline-none focus:border-white/30"
            >
              <option value="7">Last 7 days</option>
              <option value="14">Last 14 days</option>
              <option value="30">Last 30 days</option>
              <option value="60">Last 60 days</option>
              <option value="90">Last 90 days</option>
            </select>
          </div>

          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.1)" />
                <XAxis 
                  dataKey="date" 
                  stroke="rgba(255,255,255,0.5)" 
                  style={{ fontSize: '12px' }}
                />
                <YAxis 
                  stroke="rgba(255,255,255,0.5)" 
                  style={{ fontSize: '12px' }}
                />
                <Tooltip 
                  contentStyle={{ 
                    backgroundColor: 'rgba(0,0,0,0.9)', 
                    border: '1px solid rgba(255,255,255,0.2)',
                    borderRadius: '8px',
                    color: '#fff'
                  }}
                />
                <Line 
                  type="monotone" 
                  dataKey="tokens" 
                  stroke="#10b981" 
                  strokeWidth={2}
                  dot={{ fill: '#10b981', r: 4 }}
                  name="Tokens Used"
                />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}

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

      {/* Legacy Health Card (for backwards compatibility) */}
      {health && (
        <div className="glass rounded-2xl p-4 border border-white/10">
          <div className="flex items-center gap-2 mb-3">
            <Cpu className="w-4 h-4 text-white/60" />
            <h3 className="text-sm font-semibold text-white">Legacy Gemini Health</h3>
          </div>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3 text-sm">
            <div>
              <div className="text-white/50 text-xs">Model</div>
              <div className="text-white/80 font-mono text-xs">{health.model || '—'}</div>
            </div>
            <div>
              <div className="text-white/50 text-xs">Reachable</div>
              <div className={health.aiAvailable ? 'text-emerald-400' : 'text-red-400'}>
                {health.aiAvailable ? 'Yes' : 'No'}
              </div>
            </div>
            <div>
              <div className="text-white/50 text-xs">Proxy</div>
              <div className={health.proxyEnabled ? 'text-emerald-400' : 'text-white/40'}>
                {health.proxyEnabled ? 'Enabled' : 'Disabled'}
              </div>
            </div>
            <div>
              <div className="text-white/50 text-xs">Requests</div>
              <div className="text-white/80">{health.requestsToday || 0}</div>
            </div>
          </div>
        </div>
      )}

      {/* Manual Quota Reset */}
      {!confirmingReset ? (
        <button
          onClick={() => setConfirmingReset(true)}
          className="w-full px-4 py-3 rounded-lg bg-red-500/10 border border-red-500/20 
            text-red-400 hover:bg-red-500/20 transition-colors font-medium"
        >
          <div className="flex items-center justify-center gap-2">
            <RefreshCw className="w-4 h-4" />
            Emergency: Reset Daily Quota
          </div>
        </button>
      ) : (
        <div className="glass rounded-2xl p-4 border border-red-500/20">
          <div className="text-white font-medium mb-2">Confirm Quota Reset</div>
          <div className="text-white/70 text-sm mb-4">
            This will reset today's token usage to zero. This action cannot be undone.
          </div>
          <div className="flex gap-3">
            <button
              onClick={handleResetQuota}
              disabled={resetting}
              className="flex-1 px-4 py-2 rounded-lg bg-red-500 hover:bg-red-600 
                text-white font-medium transition-colors disabled:opacity-50"
            >
              {resetting ? 'Resetting...' : 'Confirm Reset'}
            </button>
            <button
              onClick={() => setConfirmingReset(false)}
              disabled={resetting}
              className="px-4 py-2 rounded-lg bg-white/10 hover:bg-white/20 
                text-white/70 hover:text-white transition-colors disabled:opacity-50"
            >
              Cancel
            </button>
          </div>
        </div>
      )}

      {/* Unanswered Questions Table */}
      <div className="glass rounded-2xl border border-white/10 overflow-hidden">
        <div className="px-4 py-3 border-b border-white/10">
          <h3 className="text-lg font-semibold text-white">Unanswered Questions</h3>
          <p className="text-white/50 text-sm mt-1">
            Questions Jaanu could not answer. Add answers to the FAQ, then mark as resolved.
          </p>
        </div>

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