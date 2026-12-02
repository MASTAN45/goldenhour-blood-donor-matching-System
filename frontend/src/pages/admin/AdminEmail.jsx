import { useState, useEffect, useMemo } from 'react';
import {
  Mail,
  RefreshCw,
  Send,
  AlertCircle,
  CheckCircle2,
  Clock,
  AlertTriangle,
  RotateCcw,
  Search,
  Check,
  CheckCheck,
  Ban,
  Terminal,
  Copy,
  Eye,
  EyeOff,
  ChevronLeft,
  ChevronRight,
  FileText,
  ArrowUpDown,
  X
} from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';

export const AdminEmail = () => {
  const toast = useToast();
  const [budget, setBudget] = useState(null);
  const [health, setHealth] = useState(null);
  const [outboxData, setOutboxData] = useState(null);
  const [audits, setAudits] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadingOutbox, setLoadingOutbox] = useState(false);
  const [loadingAudits, setLoadingAudits] = useState(false);
  const [sendingTest, setSendingTest] = useState(false);
  const [testRecipient, setTestRecipient] = useState('');
  const [retryingId, setRetryingId] = useState(null);
  const [lastRefreshedAt, setLastRefreshedAt] = useState(null);

  // Filter & Pagination states
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [typeFilter, setTypeFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [currentPage, setCurrentPage] = useState(1);
  const pageSize = 20;

  // Sorting
  const [sortField, setSortField] = useState('createdAt');
  const [sortOrder, setSortOrder] = useState('desc');

  // Privacy: revealed email IDs
  const [revealedEmails, setRevealedEmails] = useState({});

  // Expanded errors map
  const [expandedErrors, setExpandedErrors] = useState({});

  // Copied message ID tracker
  const [copiedId, setCopiedId] = useState(null);

  // Template Preview Modal
  const [previewType, setPreviewType] = useState('DONOR_WELCOME');
  const [previewContent, setPreviewContent] = useState(null);
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [showPreviewModal, setShowPreviewModal] = useState(false);
  const [previewTab, setPreviewTab] = useState('html'); // 'html' or 'text'

  const loadData = async () => {
    setLoading(true);
    try {
      const [bData, hData] = await Promise.all([
        admin.getEmailBudget().catch(() => null),
        admin.getEmailHealth().catch(() => null),
      ]);
      setBudget(bData);
      setHealth(hData);
      setLastRefreshedAt(new Date());
    } catch {
      toast('Failed to load email system status', 'error');
    } finally {
      setLoading(false);
    }
  };

  const loadOutbox = async () => {
    setLoadingOutbox(true);
    try {
      const data = await admin.getEmailOutbox({
        status: statusFilter,
        type: typeFilter,
        search: searchQuery.trim() || undefined,
        size: 500, // load rows for client-side sorting and pagination
      });
      setOutboxData(data);
      setLastRefreshedAt(new Date());
    } catch {
      // Non-critical
    } finally {
      setLoadingOutbox(false);
    }
  };

  const loadAudits = async () => {
    setLoadingAudits(true);
    try {
      const data = await admin.getPasswordResetAudits();
      setAudits(Array.isArray(data) ? data : []);
    } catch {
      // Non-critical
    } finally {
      setLoadingAudits(false);
    }
  };

  const loadPreview = async (type) => {
    setLoadingPreview(true);
    try {
      const res = await admin.previewEmail(type);
      setPreviewContent(res);
    } catch (err) {
      toast(`Failed to load preview for ${type}: ${err.message}`, 'error');
    } finally {
      setLoadingPreview(false);
    }
  };

  const handleOpenPreview = (type) => {
    const targetType = type || previewType;
    setPreviewType(targetType);
    setShowPreviewModal(true);
    loadPreview(targetType);
  };

  const handleSendTest = async (e) => {
    if (e) e.preventDefault();
    if (!testRecipient.trim()) {
      toast('Enter a real recipient address', 'error');
      return;
    }
    setSendingTest(true);
    try {
      const res = await admin.sendTestEmail(testRecipient.trim());
      if (res?.status === 'SENT') {
        toast(`Sent to ${res.recipient || testRecipient.trim()}. Message id: ${res.messageId || 'OK'}`, 'success');
        loadData();
        loadOutbox();
      } else {
        toast(`Test email failed: ${res?.error || 'Provider rejected send'}`, 'error');
      }
    } catch (err) {
      toast(`Test email refused: ${err.message || 'Invalid or test domain'}`, 'error');
    } finally {
      setSendingTest(false);
    }
  };

  const handleRequeue = async (id) => {
    setRetryingId(id);
    try {
      await admin.requeueEmailOutbox(id);
      toast(`Outbox record #${id} re-queued to PENDING`, 'success');
      loadOutbox();
      loadData();
    } catch (err) {
      toast(`Re-queue failed: ${err.message}`, 'error');
    } finally {
      setRetryingId(null);
    }
  };

  const handleCopyMessageId = (id, messageId) => {
    if (!messageId) return;
    navigator.clipboard.writeText(messageId);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  const toggleRevealEmail = (id) => {
    setRevealedEmails((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const toggleExpandError = (id) => {
    setExpandedErrors((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  useEffect(() => {
    loadData();
    loadAudits();
  }, []);

  useEffect(() => {
    loadOutbox();
    setCurrentPage(1);
  }, [statusFilter, typeFilter, searchQuery]);

  const percentUsed = budget?.percentUsed || 0;
  const barColor = percentUsed >= 90 ? 'bg-crimson' : percentUsed >= 70 ? 'bg-yellow-500' : 'bg-green-500';
  const isBrevo = health?.provider === 'brevo' || budget?.providerStatus === 'BREVO';
  const missingVars = budget?.missingVariables || [];
  const isLogMode = health?.provider === 'log' || !isBrevo;

  // Format date in IST: "15 Nov 2026, 2:08 am IST"
  const formatIST = (dateStr) => {
    if (!dateStr) return '—';
    try {
      const d = new Date(dateStr);
      if (isNaN(d.getTime())) return '—';
      const formatted = new Intl.DateTimeFormat('en-IN', {
        day: 'numeric',
        month: 'short',
        year: 'numeric',
        hour: 'numeric',
        minute: '2-digit',
        hour12: true,
        timeZone: 'Asia/Kolkata',
      }).format(d);
      return `${formatted} IST`;
    } catch {
      return '—';
    }
  };

  const maskEmailAddress = (email) => {
    if (!email || !email.includes('@')) return '***';
    const [local, domain] = email.split('@');
    const maskedLocal = local.length > 2 ? local[0] + '***' : local[0] + '*';
    return `${maskedLocal}@${domain}`;
  };

  const getStatusChip = (status) => {
    switch (status) {
      case 'SENT':
        return (
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-blue-500/20 text-blue-300 border border-blue-500/30">
            <Check className="w-3 h-3 text-blue-400" />
            SENT
          </span>
        );
      case 'DELIVERED':
        return (
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-green-500/20 text-green-300 border border-green-500/30">
            <CheckCheck className="w-3.5 h-3.5 text-green-400" />
            DELIVERED
          </span>
        );
      case 'PENDING':
        return (
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-yellow-500/20 text-yellow-300 border border-yellow-500/30">
            <Clock className="w-3 h-3 text-yellow-400" />
            PENDING
          </span>
        );
      case 'FAILED':
        return (
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-crimson/20 text-crimson border border-crimson/30">
            <AlertCircle className="w-3 h-3 text-crimson" />
            FAILED
          </span>
        );
      case 'SKIPPED':
        return (
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-slate-500/20 text-slate-300 border border-slate-500/30">
            <Ban className="w-3 h-3 text-slate-400" />
            SKIPPED
          </span>
        );
      case 'LOGGED_ONLY':
        return (
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-purple-500/20 text-purple-300 border border-purple-500/30">
            <Terminal className="w-3 h-3 text-purple-400" />
            LOGGED_ONLY
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-white/10 text-white/70 border border-white/20">
            {status}
          </span>
        );
    }
  };

  const getReasonBadge = (code) => {
    switch (code) {
      case 'QUEUED':
        return <span className="text-[11px] px-2 py-0.5 rounded-full bg-green-500/20 text-green-300 border border-green-500/30">QUEUED</span>;
      case 'TEST_DOMAIN':
        return <span className="text-[11px] px-2 py-0.5 rounded-full bg-yellow-500/20 text-yellow-300 border border-yellow-500/30">TEST_DOMAIN</span>;
      case 'NO_ACCOUNT':
        return <span className="text-[11px] px-2 py-0.5 rounded-full bg-white/10 text-white/60 border border-white/20">NO_ACCOUNT</span>;
      case 'ACCOUNT_DISABLED':
        return <span className="text-[11px] px-2 py-0.5 rounded-full bg-crimson/20 text-crimson border border-crimson/30">ACCOUNT_DISABLED</span>;
      case 'RATE_LIMITED_EMAIL':
      case 'RATE_LIMITED_IP':
        return <span className="text-[11px] px-2 py-0.5 rounded-full bg-orange-500/20 text-orange-300 border border-orange-500/30">{code}</span>;
      case 'DAILY_CAP':
      case 'BUDGET_EXHAUSTED':
        return <span className="text-[11px] px-2 py-0.5 rounded-full bg-purple-500/20 text-purple-300 border border-purple-500/30">{code}</span>;
      default:
        return <span className="text-[11px] px-2 py-0.5 rounded-full bg-white/10 text-white/70 border border-white/20">{code}</span>;
    }
  };

  // Process rows: sorting & pagination
  const processedRows = useMemo(() => {
    if (!outboxData?.rows) return [];
    let rows = [...outboxData.rows];

    rows.sort((a, b) => {
      let valA = a[sortField];
      let valB = b[sortField];

      if (sortField === 'createdAt' || sortField === 'sentAt') {
        valA = valA ? new Date(valA).getTime() : 0;
        valB = valB ? new Date(valB).getTime() : 0;
      } else if (typeof valA === 'string') {
        valA = valA.toLowerCase();
        valB = (valB || '').toLowerCase();
      }

      if (valA < valB) return sortOrder === 'asc' ? -1 : 1;
      if (valA > valB) return sortOrder === 'asc' ? 1 : -1;
      return 0;
    });

    return rows;
  }, [outboxData?.rows, sortField, sortOrder]);

  const totalRows = processedRows.length;
  const totalPages = Math.max(1, Math.ceil(totalRows / pageSize));
  const paginatedRows = useMemo(() => {
    const start = (currentPage - 1) * pageSize;
    return processedRows.slice(start, start + pageSize);
  }, [processedRows, currentPage, pageSize]);

  const toggleSort = (field) => {
    if (sortField === field) {
      setSortOrder((prev) => (prev === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortField(field);
      setSortOrder('desc');
    }
  };

  const counts = {
    all: outboxData?.rows?.length ?? 0,
    pending: outboxData?.pending ?? 0,
    sent: outboxData?.sent ?? 0,
    delivered: outboxData?.delivered ?? 0,
    failed: outboxData?.failed ?? 0,
    skipped: outboxData?.skipped ?? 0,
    loggedOnly: outboxData?.loggedOnly ?? 0,
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold flex items-center gap-3">
            <Mail className="w-7 h-7 text-crimson" />
            Email Management & Outbox Pipeline
          </h1>
          <p className="text-xs text-white/60 mt-1">
            Emergency donor alert delivery, hospital verification emails, and transactional logging.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <button
            onClick={() => handleOpenPreview('DONOR_WELCOME')}
            className="text-white/80 hover:text-white flex items-center gap-1.5 text-xs px-3 py-1.5 rounded-lg bg-slate-800 border border-white/20 hover:border-white/40 transition"
          >
            <FileText className="w-4 h-4 text-crimson" />
            Preview Templates
          </button>
          <button
            onClick={() => {
              loadData();
              loadOutbox();
              loadAudits();
            }}
            disabled={loading || loadingOutbox || loadingAudits}
            className="text-white/80 hover:text-white flex items-center gap-1.5 text-xs px-3 py-1.5 rounded-lg bg-slate-800 border border-white/20 hover:border-white/40 transition"
          >
            <RefreshCw className={`w-4 h-4 ${(loading || loadingOutbox || loadingAudits) ? 'animate-spin' : ''}`} />
            Refresh
          </button>
          {lastRefreshedAt && (
            <span className="text-[11px] text-white/40 hidden md:inline">
              Refreshed: {lastRefreshedAt.toLocaleTimeString('en-IN', { timeZone: 'Asia/Kolkata' })} IST
            </span>
          )}
        </div>
      </div>

      {/* Prominent Warning Banners */}
      {isLogMode && (
        <div className="p-4 rounded-xl bg-purple-900/30 border border-purple-500/50 text-sm text-purple-200 flex items-start gap-3">
          <Terminal className="w-5 h-5 text-purple-400 shrink-0 mt-0.5" />
          <div>
            <strong className="text-purple-300">Notice: Emails are being logged only; real delivery is disabled.</strong>
            <p className="text-xs text-purple-200/80 mt-1">
              The application is running with <code className="bg-black/30 px-1 py-0.5 rounded text-purple-300">email.provider=log</code>.
              Outbox rows transition to <code className="bg-purple-950 px-1.5 py-0.5 rounded text-purple-300 font-semibold">LOGGED_ONLY</code>.
              To enable real delivery to Brevo in production, configure the mail provider as <code className="bg-black/30 px-1 py-0.5 rounded text-purple-300">brevo</code> with your Brevo API key on the server.
            </p>
          </div>
        </div>
      )}

      {health?.stalePending && (
        <div className="p-4 rounded-xl bg-crimson/20 border border-crimson/50 text-sm text-crimson flex items-start gap-3 motion-safe:animate-pulse">
          <AlertTriangle className="w-5 h-5 shrink-0 mt-0.5" />
          <div>
            <strong>Warning: Stale Outbox Detected!</strong>
            <p className="text-xs text-crimson/90 mt-1">
              One or more emails have been in PENDING status for over 5 minutes without being claimed by the worker. Check background task scheduling and Brevo API connectivity.
            </p>
          </div>
        </div>
      )}

      {health?.hasTemplateBuildFailure && (
        <div className="p-4 rounded-xl bg-red-900/30 border border-red-500/50 text-sm text-red-200 flex items-start gap-3">
          <AlertCircle className="w-5 h-5 text-red-400 shrink-0 mt-0.5" />
          <div>
            <strong className="text-red-300">Warning: Template Build Failure Detected!</strong>
            <p className="text-xs text-red-200/80 mt-1">
              One or more outbox entries failed during email rendering. Check the Error / Reason column below for details.
            </p>
          </div>
        </div>
      )}

      {/* Worker Health Card */}
      <div className="glass p-6 rounded-2xl space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-lg font-semibold flex items-center gap-2">
            <CheckCircle2 className="w-5 h-5 text-crimson" />
            Worker Health & Telemetry
          </h3>
          <div className="flex items-center gap-2">
            {health?.buildTime && (
              <span className="text-[11px] text-white/50 font-mono">Build: {health.buildTime}</span>
            )}
            <span className={`text-xs px-3 py-1 rounded-full font-semibold ${isBrevo ? 'bg-green-500/20 text-green-300 border border-green-500/40' : 'bg-purple-500/20 text-purple-300 border border-purple-500/40'}`}>
              Provider: {health?.provider ? health.provider.toUpperCase() : (isBrevo ? 'BREVO' : 'LOG')}
            </span>
          </div>
        </div>

        <div className="grid grid-cols-2 md:grid-cols-5 gap-4">
          <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
            <p className="text-lg font-bold font-mono text-white/90">
              {health?.workerLastRunTime ? (health.workerLastRunTime === 'never' ? 'Never' : new Date(health.workerLastRunTime).toLocaleTimeString('en-IN', { timeZone: 'Asia/Kolkata' }) + ' IST') : '—'}
            </p>
            <p className="text-xs text-white/60">Worker Last Run</p>
          </div>
          <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
            <p className="text-2xl font-bold text-yellow-400">{health?.pendingCount ?? counts.pending}</p>
            <p className="text-xs text-white/60">Pending Emails</p>
          </div>
          <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
            <p className="text-2xl font-bold text-blue-400">{counts.sent}</p>
            <p className="text-xs text-white/60">Sent via Brevo</p>
          </div>
          <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
            <p className="text-2xl font-bold text-purple-400">{health?.loggedOnlyCount ?? counts.loggedOnly}</p>
            <p className="text-xs text-white/60">Logged Only</p>
          </div>
          <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
            <p className="text-2xl font-bold text-crimson">{health?.failed24h ?? counts.failed}</p>
            <p className="text-xs text-white/60">Failed (Last 24h)</p>
          </div>
        </div>
      </div>

      {/* Daily Budget Status */}
      {budget && (
        <div className="glass p-6 rounded-2xl space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-lg font-semibold">Daily Email Budget</h3>
            <span className={`text-xs px-3 py-1 rounded-full ${isBrevo ? 'bg-green-500/20 text-green-300 border border-green-500/30' : 'bg-slate-700 text-slate-300 border border-slate-600'}`}>
              Provider: {isBrevo ? `BREVO (${budget.senderDomain || 'active'})` : `LOG MODE (${missingVars.join(', ') || 'dev'})`}
            </span>
          </div>

          {missingVars.length > 0 && (
            <div className="flex items-center gap-2 p-3 bg-yellow-500/10 border border-yellow-500/20 rounded-xl text-xs text-yellow-300">
              <AlertCircle className="w-4 h-4 shrink-0 text-yellow-400" />
              <span>Missing configuration: <strong>{missingVars.join(', ')}</strong>. Outbox operates in LOG mode until variables are defined.</span>
            </div>
          )}

          <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
            <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
              <p className="text-2xl font-bold text-green-400">{budget.sent}</p>
              <p className="text-xs text-white/60">Sent Today</p>
            </div>
            <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
              <p className="text-2xl font-bold text-white/90">{budget.remaining}</p>
              <p className="text-xs text-white/60">Remaining</p>
            </div>
            <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
              <p className="text-2xl font-bold text-white/90">{budget.limit}</p>
              <p className="text-xs text-white/60">Daily Limit</p>
            </div>
            <div className="p-4 rounded-xl bg-slate-900/60 border border-white/5 text-center">
              <p className="text-2xl font-bold text-purple-400">{budget.reserved}</p>
              <p className="text-xs text-white/60">Security Reserve</p>
            </div>
          </div>

          <div>
            <div className="flex items-center justify-between text-sm mb-1">
              <span className="text-white/60">Usage</span>
              <span className="text-white/80">{percentUsed}%</span>
            </div>
            <div className="h-3 bg-white/10 rounded-full overflow-hidden">
              <div
                className={`h-full ${barColor} transition-all duration-500 rounded-full`}
                style={{ width: `${Math.min(100, percentUsed)}%` }}
              />
            </div>
          </div>
        </div>
      )}

      {/* Transactional Test Email Card */}
      <div className="glass p-6 rounded-2xl space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-semibold flex items-center gap-2">
            <Send className="w-5 h-5 text-crimson" />
            Send Transactional Test Email
          </h3>
          <span className="text-xs text-white/50">Provider: {isBrevo ? 'Brevo Transactional API v3' : 'Log Mode'}</span>
        </div>
        <p className="text-xs text-white/60">
          Sends an immediate transactional test email to verify DNS, SPF, DKIM, and API connectivity. Reserved test domains (<code className="text-gold">.test</code>, <code className="text-gold">.example</code>, <code className="text-gold">.invalid</code>, <code className="text-gold">.localhost</code>) are strictly refused.
        </p>
        <form onSubmit={handleSendTest} className="flex flex-col sm:flex-row gap-3">
          <input
            type="email"
            value={testRecipient}
            onChange={(e) => setTestRecipient(e.target.value)}
            placeholder="Enter real recipient address (e.g. your Gmail)"
            required
            className="flex-1 px-4 py-2 bg-slate-900/80 border border-white/20 rounded-xl text-sm focus:outline-none focus:ring-2 focus:ring-crimson placeholder-white/40 font-mono text-white"
          />
          <button
            type="submit"
            disabled={sendingTest || !testRecipient.trim()}
            className="px-5 py-2 bg-crimson text-white rounded-xl text-sm font-semibold hover:bg-crimson/90 disabled:opacity-50 flex items-center justify-center gap-2 transition shrink-0"
          >
            <Send className={`w-4 h-4 ${sendingTest ? 'motion-safe:animate-pulse' : ''}`} />
            {sendingTest ? 'Sending...' : 'Send Test Email'}
          </button>
        </form>
      </div>

      {/* Outbox Observability Table & Card Section */}
      <div className="glass p-6 rounded-2xl space-y-4">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div>
            <h3 className="text-lg font-semibold flex items-center gap-2">
              <Clock className="w-5 h-5 text-crimson" />
              Email Outbox Log
            </h3>
            <p className="text-xs text-white/50 mt-0.5">
              Showing {paginatedRows.length} of {totalRows} records
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5 text-xs">
            {/* Search Input */}
            <div className="flex items-center gap-1.5 bg-slate-900 border border-white/20 rounded-lg px-3 py-1.5">
              <Search className="w-3.5 h-3.5 text-white/50" />
              <input
                type="text"
                placeholder="Search recipient, error, msg ID..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="bg-transparent text-xs text-white focus:outline-none placeholder-white/40 w-44"
              />
            </div>

            {/* Status Filter */}
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="bg-slate-800 text-slate-100 border border-white/20 rounded-lg px-3 py-1.5 text-xs focus:outline-none focus:ring-2 focus:ring-crimson font-medium"
            >
              <option value="ALL" className="bg-slate-800 text-white">All Statuses ({counts.all})</option>
              <option value="PENDING" className="bg-slate-800 text-white">PENDING ({counts.pending})</option>
              <option value="SENT" className="bg-slate-800 text-white">SENT ({counts.sent})</option>
              <option value="DELIVERED" className="bg-slate-800 text-white">DELIVERED ({counts.delivered})</option>
              <option value="FAILED" className="bg-slate-800 text-white">FAILED ({counts.failed})</option>
              <option value="SKIPPED" className="bg-slate-800 text-white">SKIPPED ({counts.skipped})</option>
              <option value="LOGGED_ONLY" className="bg-slate-800 text-white">LOGGED_ONLY ({counts.loggedOnly})</option>
            </select>

            {/* Type Filter */}
            <select
              value={typeFilter}
              onChange={(e) => setTypeFilter(e.target.value)}
              className="bg-slate-800 text-slate-100 border border-white/20 rounded-lg px-3 py-1.5 text-xs focus:outline-none focus:ring-2 focus:ring-crimson font-medium"
            >
              <option value="ALL" className="bg-slate-800 text-white">All Types</option>
              <option value="DONOR_WELCOME" className="bg-slate-800 text-white">DONOR_WELCOME</option>
              <option value="HOSPITAL_WELCOME" className="bg-slate-800 text-white">HOSPITAL_WELCOME</option>
              <option value="HOSPITAL_APPROVED" className="bg-slate-800 text-white">HOSPITAL_APPROVED</option>
              <option value="HOSPITAL_REJECTED" className="bg-slate-800 text-white">HOSPITAL_REJECTED</option>
              <option value="HOSPITAL_SUSPENDED" className="bg-slate-800 text-white">HOSPITAL_SUSPENDED</option>
              <option value="PASSWORD_RESET_REQUEST" className="bg-slate-800 text-white">PASSWORD_RESET_REQUEST</option>
              <option value="PASSWORD_RESET" className="bg-slate-800 text-white">PASSWORD_RESET</option>
              <option value="PASSWORD_CHANGED" className="bg-slate-800 text-white">PASSWORD_CHANGED</option>
              <option value="REQUEST_ALERT_CRITICAL" className="bg-slate-800 text-white">REQUEST_ALERT_CRITICAL</option>
              <option value="REQUEST_ALERT_URGENT" className="bg-slate-800 text-white">REQUEST_ALERT_URGENT</option>
              <option value="REQUEST_ALERT_ROUTINE" className="bg-slate-800 text-white">REQUEST_ALERT_ROUTINE</option>
              <option value="ACCEPTED_CONFIRMATION" className="bg-slate-800 text-white">ACCEPTED_CONFIRMATION</option>
              <option value="DONATION_THANK_YOU" className="bg-slate-800 text-white">DONATION_THANK_YOU</option>
              <option value="COOLDOWN_REMINDER" className="bg-slate-800 text-white">COOLDOWN_REMINDER</option>
            </select>
          </div>
        </div>

        {totalRows === 0 ? (
          <div className="py-12 text-center space-y-2">
            <Mail className="w-10 h-10 text-white/20 mx-auto" />
            <p className="text-sm font-semibold text-white/70">No email records found</p>
            <p className="text-xs text-white/40">Try adjusting your status or type filters above.</p>
          </div>
        ) : (
          <>
            {/* Desktop Table View (>= 768px) */}
            <div className="hidden md:block overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="border-b border-white/10 text-white/60 select-none">
                    <th className="pb-2.5 font-medium cursor-pointer" onClick={() => toggleSort('id')}>
                      <div className="flex items-center gap-1">ID <ArrowUpDown className="w-3 h-3" /></div>
                    </th>
                    <th className="pb-2.5 font-medium cursor-pointer" onClick={() => toggleSort('emailType')}>
                      <div className="flex items-center gap-1">Type <ArrowUpDown className="w-3 h-3" /></div>
                    </th>
                    <th className="pb-2.5 font-medium">Recipient</th>
                    <th className="pb-2.5 font-medium cursor-pointer" onClick={() => toggleSort('status')}>
                      <div className="flex items-center gap-1">Status <ArrowUpDown className="w-3 h-3" /></div>
                    </th>
                    <th className="pb-2.5 font-medium text-center cursor-pointer" onClick={() => toggleSort('attempts')}>
                      <div className="flex items-center justify-center gap-1">Attempts <ArrowUpDown className="w-3 h-3" /></div>
                    </th>
                    <th className="pb-2.5 font-medium">Error / Reason</th>
                    <th className="pb-2.5 font-medium">Message ID</th>
                    <th className="pb-2.5 font-medium cursor-pointer" onClick={() => toggleSort('createdAt')}>
                      <div className="flex items-center gap-1">Created (IST) <ArrowUpDown className="w-3 h-3" /></div>
                    </th>
                    <th className="pb-2.5 font-medium text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-white/5 font-mono">
                  {paginatedRows.map((row) => {
                    const isRevealed = revealedEmails[row.id];
                    const isErrorExpanded = expandedErrors[row.id];
                    const isCopied = copiedId === row.id;
                    const canRequeue = row.status === 'LOGGED_ONLY' || row.status === 'FAILED' || row.status === 'SKIPPED' || row.status === 'PENDING';

                    return (
                      <tr key={row.id} className="hover:bg-white/5 transition">
                        <td className="py-3 text-white/50">#{row.id}</td>
                        <td className="py-3 font-sans font-medium text-white/90">
                          <button
                            onClick={() => handleOpenPreview(row.emailType)}
                            className="hover:text-crimson hover:underline text-left"
                            title="Click to preview template"
                          >
                            {row.emailType}
                          </button>
                        </td>
                        <td className="py-3 text-white/80">
                          <div className="flex items-center gap-1.5 font-mono">
                            <span>{row.recipientEmail}</span>
                          </div>
                        </td>
                        <td className="py-3 font-sans">{getStatusChip(row.status)}</td>
                        <td className="py-3 text-center">{row.attempts}</td>
                        <td className="py-3 text-white/70 max-w-xs font-sans">
                          {row.lastError ? (
                            <div>
                              <p className={`text-[11px] text-red-300 ${isErrorExpanded ? '' : 'truncate'}`}>
                                {row.lastError}
                              </p>
                              {row.lastError.length > 40 && (
                                <button
                                  onClick={() => toggleExpandError(row.id)}
                                  className="text-[10px] text-white/40 hover:text-white underline mt-0.5"
                                >
                                  {isErrorExpanded ? 'Show less' : 'Expand error'}
                                </button>
                              )}
                            </div>
                          ) : (
                            <span className="text-white/30">—</span>
                          )}
                        </td>
                        <td className="py-3 text-white/70">
                          {row.providerMessageId ? (
                            <div className="flex items-center gap-1">
                              <span className="truncate max-w-[100px]" title={row.providerMessageId}>
                                {row.providerMessageId.substring(0, 10)}...
                              </span>
                              <button
                                onClick={() => handleCopyMessageId(row.id, row.providerMessageId)}
                                className="text-white/40 hover:text-white p-1 rounded hover:bg-white/10 transition"
                                title="Copy Message ID"
                              >
                                {isCopied ? <Check className="w-3 h-3 text-green-400" /> : <Copy className="w-3 h-3" />}
                              </button>
                            </div>
                          ) : (
                            <span className="text-white/30">—</span>
                          )}
                        </td>
                        <td className="py-3 text-white/60 whitespace-nowrap font-sans text-[11px]">
                          {formatIST(row.createdAt)}
                        </td>
                        <td className="py-3 font-sans text-right">
                          {canRequeue && (
                            <button
                              onClick={() => handleRequeue(row.id)}
                              disabled={retryingId === row.id}
                              className="px-2.5 py-1 rounded bg-slate-800 hover:bg-slate-700 border border-white/20 text-white/90 text-[11px] inline-flex items-center gap-1 transition disabled:opacity-50"
                              title="Re-queue this email for processing"
                            >
                              <RotateCcw className={`w-3 h-3 ${retryingId === row.id ? 'animate-spin' : ''}`} />
                              Re-queue
                            </button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            {/* Mobile Card View (< 768px) */}
            <div className="md:hidden space-y-3">
              {paginatedRows.map((row) => {
                const isRevealed = revealedEmails[row.id];
                const isCopied = copiedId === row.id;
                const canRequeue = row.status === 'LOGGED_ONLY' || row.status === 'FAILED' || row.status === 'SKIPPED' || row.status === 'PENDING';

                return (
                  <div key={row.id} className="p-4 rounded-xl bg-slate-900/80 border border-white/10 space-y-2.5">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-mono text-white/50">#{row.id}</span>
                      {getStatusChip(row.status)}
                    </div>
                    <div className="flex items-center justify-between">
                      <button
                        onClick={() => handleOpenPreview(row.emailType)}
                        className="text-sm font-semibold text-white/90 hover:text-crimson text-left"
                      >
                        {row.emailType}
                      </button>
                      <span className="text-[11px] text-white/50 font-mono">Attempts: {row.attempts}</span>
                    </div>
                    <div className="flex items-center justify-between text-xs text-white/70">
                      <span>Recipient:</span>
                      <div className="flex items-center gap-1.5 font-mono">
                        <span>{row.recipientEmail}</span>
                      </div>
                    </div>
                    {row.lastError && (
                      <div className="p-2 rounded bg-red-950/40 border border-red-500/30 text-[11px] text-red-300">
                        <strong>Error:</strong> {row.lastError}
                      </div>
                    )}
                    {row.providerMessageId && (
                      <div className="flex items-center justify-between text-xs text-white/60 font-mono">
                        <span>Msg ID:</span>
                        <div className="flex items-center gap-1">
                          <span className="truncate max-w-[150px]">{row.providerMessageId}</span>
                          <button onClick={() => handleCopyMessageId(row.id, row.providerMessageId)} className="text-white/40">
                            {isCopied ? <Check className="w-3 h-3 text-green-400" /> : <Copy className="w-3 h-3" />}
                          </button>
                        </div>
                      </div>
                    )}
                    <div className="flex items-center justify-between pt-2 border-t border-white/10 text-xs">
                      <span className="text-[11px] text-white/40">{formatIST(row.createdAt)}</span>
                      {canRequeue && (
                        <button
                          onClick={() => handleRequeue(row.id)}
                          disabled={retryingId === row.id}
                          className="px-3 py-1 rounded bg-slate-800 hover:bg-slate-700 border border-white/20 text-white text-xs inline-flex items-center gap-1.5"
                        >
                          <RotateCcw className={`w-3 h-3 ${retryingId === row.id ? 'animate-spin' : ''}`} />
                          Re-queue
                        </button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>

            {/* Pagination Controls */}
            <div className="flex flex-col sm:flex-row items-center justify-between gap-3 pt-3 border-t border-white/10 text-xs">
              <span className="text-white/50">
                Page {currentPage} of {totalPages} ({totalRows} total items)
              </span>
              <div className="flex items-center gap-2">
                <button
                  onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
                  disabled={currentPage <= 1}
                  className="px-3 py-1.5 rounded-lg bg-slate-800 border border-white/20 text-white disabled:opacity-40 disabled:cursor-not-allowed flex items-center gap-1"
                >
                  <ChevronLeft className="w-3.5 h-3.5" /> Previous
                </button>
                <div className="flex items-center gap-1">
                  {Array.from({ length: Math.min(5, totalPages) }, (_, i) => {
                    let pageNum = i + 1;
                    if (totalPages > 5 && currentPage > 3) {
                      pageNum = Math.min(totalPages, currentPage - 2 + i);
                    }
                    return (
                      <button
                        key={pageNum}
                        onClick={() => setCurrentPage(pageNum)}
                        className={`w-7 h-7 rounded-lg text-xs font-semibold ${
                          currentPage === pageNum ? 'bg-crimson text-white' : 'bg-slate-800 text-white/70 hover:bg-slate-700'
                        }`}
                      >
                        {pageNum}
                      </button>
                    );
                  })}
                </div>
                <button
                  onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
                  disabled={currentPage >= totalPages}
                  className="px-3 py-1.5 rounded-lg bg-slate-800 border border-white/20 text-white disabled:opacity-40 disabled:cursor-not-allowed flex items-center gap-1"
                >
                  Next <ChevronRight className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          </>
        )}
      </div>

      {/* Password Reset Audits Section */}
      <div className="glass p-6 rounded-2xl space-y-4">
        <h3 className="text-lg font-semibold flex items-center gap-2">
          <Terminal className="w-5 h-5 text-crimson" />
          Password Reset Audit Trail
        </h3>
        <p className="text-xs text-white/60">
          All password reset requests record an explicit audit reason code without disclosing whether an account exists to callers.
        </p>

        {audits.length === 0 ? (
          <p className="text-xs text-white/50 py-4 text-center">No password reset audit records yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-white/10 text-white/50">
                  <th className="pb-2 font-medium">Timestamp (IST)</th>
                  <th className="pb-2 font-medium">Recipient</th>
                  <th className="pb-2 font-medium">Reason Code</th>
                  <th className="pb-2 font-medium">IP Address</th>
                  <th className="pb-2 font-medium">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5 font-mono">
                {audits.map((a) => (
                  <tr key={a.id} className="hover:bg-white/5 transition">
                    <td className="py-2.5 text-white/60 font-sans">{formatIST(a.createdAt)}</td>
                    <td className="py-2.5 text-white/80">{a.email}</td>
                    <td className="py-2.5 font-sans">{getReasonBadge(a.reasonCode)}</td>
                    <td className="py-2.5 text-white/60">{a.ipAddress || '—'}</td>
                    <td className="py-2.5 text-white/60 font-sans max-w-xs truncate" title={a.details || ''}>
                      {a.details || '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Template Preview Modal */}
      {showPreviewModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
          <div className="max-w-3xl w-full bg-slate-900 border border-white/20 rounded-2xl p-6 space-y-4 shadow-2xl max-h-[90vh] flex flex-col">
            <div className="flex items-center justify-between border-b border-white/10 pb-3">
              <div>
                <h3 className="text-lg font-bold text-white flex items-center gap-2">
                  <FileText className="w-5 h-5 text-crimson" />
                  Medical-Grade Email Preview
                </h3>
                <p className="text-xs text-white/60">Live rendering with sample clinical data</p>
              </div>
              <button
                onClick={() => setShowPreviewModal(false)}
                className="text-white/40 hover:text-white p-1 rounded-lg hover:bg-white/10"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <span className="text-xs text-white/60">Template:</span>
                <select
                  value={previewType}
                  onChange={(e) => {
                    setPreviewType(e.target.value);
                    loadPreview(e.target.value);
                  }}
                  className="bg-slate-800 text-slate-100 border border-white/20 rounded-lg px-3 py-1.5 text-xs focus:outline-none focus:ring-2 focus:ring-crimson font-medium"
                >
                  <option value="DONOR_WELCOME" className="bg-slate-800 text-white">DONOR_WELCOME</option>
                  <option value="HOSPITAL_WELCOME" className="bg-slate-800 text-white">HOSPITAL_WELCOME</option>
                  <option value="HOSPITAL_APPROVED" className="bg-slate-800 text-white">HOSPITAL_APPROVED</option>
                  <option value="HOSPITAL_REJECTED" className="bg-slate-800 text-white">HOSPITAL_REJECTED</option>
                  <option value="HOSPITAL_SUSPENDED" className="bg-slate-800 text-white">HOSPITAL_SUSPENDED</option>
                  <option value="PASSWORD_RESET" className="bg-slate-800 text-white">PASSWORD_RESET</option>
                  <option value="PASSWORD_CHANGED" className="bg-slate-800 text-white">PASSWORD_CHANGED</option>
                  <option value="REQUEST_ALERT_CRITICAL" className="bg-slate-800 text-white">REQUEST_ALERT_CRITICAL</option>
                  <option value="REQUEST_ALERT_URGENT" className="bg-slate-800 text-white">REQUEST_ALERT_URGENT</option>
                  <option value="REQUEST_ALERT_ROUTINE" className="bg-slate-800 text-white">REQUEST_ALERT_ROUTINE</option>
                  <option value="ACCEPTED_CONFIRMATION" className="bg-slate-800 text-white">ACCEPTED_CONFIRMATION</option>
                  <option value="DONATION_THANK_YOU" className="bg-slate-800 text-white">DONATION_THANK_YOU</option>
                  <option value="COOLDOWN_REMINDER" className="bg-slate-800 text-white">COOLDOWN_REMINDER</option>
                </select>
              </div>

              <div className="flex items-center gap-1 bg-slate-800 p-1 rounded-lg border border-white/10">
                <button
                  onClick={() => setPreviewTab('html')}
                  className={`text-xs px-3 py-1 rounded-md font-medium transition ${
                    previewTab === 'html' ? 'bg-crimson text-white' : 'text-white/60 hover:text-white'
                  }`}
                >
                  HTML Preview
                </button>
                <button
                  onClick={() => setPreviewTab('text')}
                  className={`text-xs px-3 py-1 rounded-md font-medium transition ${
                    previewTab === 'text' ? 'bg-crimson text-white' : 'text-white/60 hover:text-white'
                  }`}
                >
                  Plain-Text Twin
                </button>
              </div>
            </div>

            {loadingPreview ? (
              <div className="py-20 text-center space-y-2">
                <RefreshCw className="w-8 h-8 text-crimson animate-spin mx-auto" />
                <p className="text-xs text-white/50">Rendering template preview...</p>
              </div>
            ) : previewContent ? (
              <div className="flex-1 overflow-y-auto space-y-3">
                <div className="p-3 rounded-lg bg-slate-950 border border-white/10 text-xs space-y-1">
                  <div className="text-white/50">Subject: <span className="text-white font-semibold">{previewContent.subject}</span></div>
                  <div className="text-white/50">Type: <span className="text-crimson font-mono">{previewContent.type}</span></div>
                </div>

                {previewTab === 'html' ? (
                  <div className="border border-white/10 rounded-xl overflow-hidden bg-slate-950 p-2">
                    <iframe
                      title="Email Preview"
                      srcDoc={previewContent.html}
                      className="w-full h-[450px] border-0 rounded-lg bg-slate-900"
                      sandbox="allow-same-origin"
                    />
                  </div>
                ) : (
                  <pre className="p-4 rounded-xl bg-slate-950 border border-white/10 text-xs font-mono text-slate-200 whitespace-pre-wrap leading-relaxed h-[450px] overflow-y-auto">
                    {previewContent.text}
                  </pre>
                )}
              </div>
            ) : (
              <p className="text-xs text-white/40 py-10 text-center">No preview available.</p>
            )}

            <div className="flex justify-end pt-2 border-t border-white/10">
              <button
                onClick={() => setShowPreviewModal(false)}
                className="px-4 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-white text-xs border border-white/20 transition"
              >
                Close Preview
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
