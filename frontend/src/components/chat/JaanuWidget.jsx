import { useState, useRef, useEffect, useCallback } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { motion, AnimatePresence } from 'framer-motion';
import { X, Send, ThumbsUp, ThumbsDown, Copy, Trash2, RotateCcw, ChevronRight, Heart } from 'lucide-react';
import { chat, donor } from '../../lib/api';
import { useAuth } from '../../context/AuthContext';
import { SPRINGS, DURATIONS, useReducedMotionSafe, usePageVisible } from '../../motion';

const STORAGE_KEY = 'jaanu_chat_history';
const MAX_HISTORY = 30;
const MAX_MSG_LEN = 500;

const QUICK_QUESTIONS = {
  DONOR: [
    'When can I donate next?',
    'Am I eligible to donate?',
    'Why am I not getting alerts?',
    'What is missing in my profile?',
    'How many donations have I made?',
  ],
  REQUESTER: [
    'Is my hospital approved?',
    'How do I post a blood request?',
    'Why was my request not matched?',
    'How many donors accepted my request?',
  ],
  ADMIN: [
    'How many hospitals are pending?',
    'Why did an email fail?',
    'What is today\'s email budget?',
  ],
};

function getWelcome(role, firstName) {
  if (role === 'ADMIN') return 'Hello, I am Jaanu. Ask me about hospital verification, the email queue or system settings.';
  if (role === 'REQUESTER') return 'Hello, I am Jaanu. Ask me about verification, posting requests or how donors are matched.';
  const name = firstName ? ` ${firstName}` : '';
  return `Hello${name ? name + ',' : ','} I am Jaanu, the GoldenHour assistant. Ask me about donating blood, your alerts, your profile or how requests work. I am not a doctor, so for medical advice please ask the blood bank or a doctor.`;
}

function formatTime(ts) {
  return new Date(ts).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

function renderInlineFormatting(line, lineIndex) {
  const parts = [];
  const tokenRegex = /(\*\*[^*]+\*\*|\*[^*]+\*|`[^`]+`)/g;
  let lastIndex = 0;
  let match;
  let keyIdx = 0;

  while ((match = tokenRegex.exec(line)) !== null) {
    if (match.index > lastIndex) {
      parts.push(line.slice(lastIndex, match.index));
    }
    const token = match[0];
    if (token.startsWith('**') && token.endsWith('**')) {
      parts.push(<strong key={`${lineIndex}-${keyIdx++}`}>{token.slice(2, -2)}</strong>);
    } else if (token.startsWith('*') && token.endsWith('*')) {
      parts.push(<em key={`${lineIndex}-${keyIdx++}`}>{token.slice(1, -1)}</em>);
    } else if (token.startsWith('`') && token.endsWith('`')) {
      parts.push(
        <code key={`${lineIndex}-${keyIdx++}`} className="px-1 py-0.5 rounded bg-white/10 text-xs">
          {token.slice(1, -1)}
        </code>
      );
    }
    lastIndex = match.index + token.length;
  }

  if (lastIndex < line.length) {
    parts.push(line.slice(lastIndex));
  }
  return parts;
}

function renderMarkdownLite(text) {
  if (!text) return null;
  const lines = String(text).split('\n');
  return lines.map((line, idx) => (
    <span key={idx}>
      {renderInlineFormatting(line, idx)}
      {idx < lines.length - 1 && <br />}
    </span>
  ));
}

export const JaanuWidget = () => {
  const { user } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [donorFirstName, setDonorFirstName] = useState('');
  const scrollRef = useRef(null);
  const inputRef = useRef(null);
  const panelRef = useRef(null);
  const prevUserKeyRef = useRef(null);
  const sendingRef = useRef(false);

  const role = user?.role || 'DONOR';
  const userKey = user ? String(user.userId || user.id || user.email || role) : 'anon';
  const firstName = user?.name ? user.name.trim().split(/\s+/)[0] : donorFirstName;
  const reduced = useReducedMotionSafe();
  const pageVisible = usePageVisible();
  const showAmbientPulse = !reduced && pageVisible;

  // Fetch donor first name if AuthContext doesn't carry user.name
  useEffect(() => {
    let active = true;
    if (user?.name) {
      setDonorFirstName(user.name.trim().split(/\s+/)[0]);
      return;
    }
    if (user && role === 'DONOR' && typeof donor?.getProfile === 'function') {
      donor.getProfile()
        .then((profile) => {
          if (active && profile?.fullName) {
            setDonorFirstName(profile.fullName.trim().split(/\s+/)[0]);
          }
        })
        .catch(() => {});
    } else {
      setDonorFirstName('');
    }
    return () => { active = false; };
  }, [user, role]);

  // Load history for current user, or clear when logging out / switching user
  useEffect(() => {
    if (prevUserKeyRef.current !== null && prevUserKeyRef.current !== userKey) {
      setMessages([]);
      if (userKey === 'anon') {
        sessionStorage.removeItem(STORAGE_KEY);
      }
    }
    prevUserKeyRef.current = userKey;

    if (!user) {
      setMessages([]);
      sessionStorage.removeItem(STORAGE_KEY);
      return;
    }

    try {
      const saved = sessionStorage.getItem(STORAGE_KEY);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (Array.isArray(parsed)) {
          setMessages(parsed);
        } else if (parsed && parsed.userKey === userKey && Array.isArray(parsed.messages)) {
          setMessages(parsed.messages);
        } else {
          setMessages([]);
          sessionStorage.removeItem(STORAGE_KEY);
        }
      }
    } catch { /* ignore */ }
  }, [user, userKey]);

  // Save history to sessionStorage
  useEffect(() => {
    if (messages.length > 0 && user) {
      const toSave = { userKey, messages: messages.slice(-MAX_HISTORY) };
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(toSave));
    }
  }, [messages, user, userKey]);

  // Auto-scroll
  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight;
    }
  }, [messages, open]);

  // Focus input when opening
  useEffect(() => {
    if (open && inputRef.current) {
      setTimeout(() => inputRef.current?.focus(), 150);
    }
  }, [open]);

  // Auto-close chatbot on route change (Phase 7 requirement)
  useEffect(() => {
    if (open) {
      setOpen(false);
    }
  }, [location.pathname]);

  // Keyboard shortcut: "?" to toggle
  useEffect(() => {
    const handler = (e) => {
      if (e.key === '?' && !e.ctrlKey && !e.metaKey && !e.altKey) {
        const tag = document.activeElement?.tagName;
        if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || document.activeElement?.isContentEditable) return;
        e.preventDefault();
        setOpen((prev) => !prev);
      }
      if (e.key === 'Escape' && open) {
        setOpen(false);
      }
    };
    document.addEventListener('keydown', handler);
    return () => document.removeEventListener('keydown', handler);
  }, [open]);

  const sendMessage = useCallback(async (text, opts = {}) => {
    const isRetry = Boolean(opts?.isRetry);
    if (!text?.trim() || sendingRef.current) return;
    const trimmed = text.trim();
    sendingRef.current = true;
    const ts = Date.now();
    const userMsg = { id: `u-${ts}`, role: 'user', text: trimmed, ts };
    setMessages((prev) => [...prev, userMsg]);
    setInput('');
    setSending(true);

    try {
      const res = await chat.send(trimmed);
      const botMsg = {
        id: res.id || `b-${Date.now()}`,
        role: 'bot',
        text: res.reply,
        answerShort: res.answer_short || null,
        faqId: res.faq_id || null,
        source: res.source,
        suggestions: res.suggestions || [],
        actions: res.actions || [],
        ts: Date.now(),
        feedback: null,
      };
      setMessages((prev) => [...prev, botMsg]);
    } catch (err) {
      if (import.meta.env.DEV) {
        console.error('Jaanu request failed:', {
          status: err?.status ?? 0,
          code: err?.code || null,
          message: err?.message || null,
          body: err?.body || null,
        });
      }

      let errorText;
      let canRetry = false;
      if (err?.status === 429) {
        errorText = 'You are sending messages too quickly. Please wait a minute.';
      } else if (err?.status === 401) {
        errorText = err?.code === 'ACCESS_PROBLEM'
          ? err.message
          : 'Your session has ended. Please sign in again.';
      } else if (err?.status === 404 || (err?.status && err.status >= 500)) {
        errorText = 'Jaanu is unavailable right now. Please try again in a moment.';
        canRetry = !isRetry;
      } else if (!err?.status) {
        errorText = 'Check your connection and try again.';
        canRetry = !isRetry;
      } else {
        errorText = err?.message || 'Jaanu is unavailable right now. Please try again in a moment.';
        canRetry = !isRetry;
      }

      const errorMsg = {
        id: `e-${Date.now()}`,
        role: 'bot',
        text: errorText,
        source: 'error',
        suggestions: [],
        actions: [],
        ts: Date.now(),
        canRetry,
        retryText: trimmed,
      };
      setMessages((prev) => [...prev, errorMsg]);
      // Preserve typed message on failure so the user does not lose it
      setInput(trimmed);
    } finally {
      sendingRef.current = false;
      setSending(false);
    }
  }, []);

  const handleSubmit = (e) => {
    e.preventDefault();
    sendMessage(input);
  };

  const handleFeedback = async (msgId, helpful) => {
    setMessages((prev) =>
      prev.map((m) => (m.id === msgId ? { ...m, feedback: helpful } : m))
    );
    try {
      await chat.feedback(String(msgId), helpful, null);
    } catch { /* ignore */ }
  };

  const handleCopy = (text) => {
    navigator.clipboard?.writeText(text);
  };

  const handleClear = () => {
    setMessages([]);
    sessionStorage.removeItem(STORAGE_KEY);
  };

  const handleAction = (route) => {
    if (route) {
      navigate(route);
      setOpen(false);
    }
  };

  const handleRetry = (errorMsgId, text) => {
    if (!text) return;
    setMessages((prev) =>
      prev.map((m) => (m.id === errorMsgId ? { ...m, canRetry: false } : m))
    );
    sendMessage(text, { isRetry: true });
  };

  const quickQuestions = QUICK_QUESTIONS[role] || QUICK_QUESTIONS.DONOR;
  const welcomeMsg = getWelcome(role, firstName);

  return (
    <>
      {/* Launcher Button */}
      <AnimatePresence>
        {!open && (
          <motion.button
            initial={reduced ? { opacity: 0 } : { scale: 0, opacity: 0 }}
            animate={reduced ? { opacity: 1 } : { scale: 1, opacity: 1 }}
            exit={reduced ? { opacity: 0 } : { scale: 0, opacity: 0 }}
            whileTap={reduced ? undefined : { scaleX: 1.08, scaleY: 0.92 }}
            transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.squash}
            onClick={() => setOpen(true)}
            aria-label="Open Jaanu assistant"
            title="Any doubts? Ask Jaanu."
            className="fixed bottom-20 md:bottom-6 right-4 md:right-6 z-50 w-14 h-14 md:w-16 md:h-16 rounded-full
              bg-gradient-to-br from-crimson to-rose-700 text-white shadow-lg shadow-crimson/30
              flex items-center justify-center hover:scale-105 transition-transform
              focus:outline-none focus-visible:ring-2 focus-visible:ring-crimson focus-visible:ring-offset-2 focus-visible:ring-offset-black"
          >
            <span className="text-xl font-bold font-serif">J</span>
            <span
              className={`absolute -top-1 -right-1 w-3 h-3 bg-emerald-400 rounded-full border-2 border-black ${
                showAmbientPulse ? 'motion-safe:animate-pulse' : ''
              }`}
            />
          </motion.button>
        )}
      </AnimatePresence>

      {/* Chat Panel */}
      <AnimatePresence>
        {open && (
          <motion.div
            ref={panelRef}
            role="dialog"
            aria-label="Jaanu assistant"
            aria-modal="true"
            initial={reduced ? { opacity: 0 } : { opacity: 0, y: 16, scale: 0.96 }}
            animate={reduced ? { opacity: 1 } : { opacity: 1, y: 0, scale: 1 }}
            exit={reduced ? { opacity: 0 } : { opacity: 0, y: 16, scale: 0.96 }}
            transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
            className="fixed bottom-0 right-0 md:bottom-6 md:right-6 z-50
              w-full md:w-[400px] h-[90vh] md:h-[600px] md:max-h-[80vh] md:rounded-2xl
              chat-panel flex flex-col overflow-hidden"
          >
            {/* Header */}
            <div className="flex items-center justify-between px-4 py-3 border-b border-white/10 bg-black/20">
              <div className="flex items-center gap-3">
                <div className="w-9 h-9 rounded-full bg-gradient-to-br from-crimson to-rose-700 flex items-center justify-center">
                  <span className="text-white font-bold text-sm font-serif">J</span>
                </div>
                <div>
                  <h2 className="text-sm font-semibold text-white leading-none">Jaanu</h2>
                  <p className="text-[11px] text-white/50 mt-0.5">Any doubts? Ask Jaanu.</p>
                </div>
              </div>
              <div className="flex items-center gap-1">
                <button
                  onClick={handleClear}
                  className="p-1.5 rounded-lg text-white/50 hover:text-white hover:bg-white/10 transition-colors"
                  title="Clear chat"
                  aria-label="Clear chat history"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
                <button
                  onClick={() => setOpen(false)}
                  className="p-1.5 rounded-lg text-white/50 hover:text-white hover:bg-white/10 transition-colors"
                  aria-label="Close Jaanu"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            </div>

            {/* Messages */}
            <div ref={scrollRef} className="flex-1 overflow-y-auto p-4 space-y-3" aria-live="polite">
              {/* Welcome */}
              {messages.length === 0 && (
                <div className="space-y-3">
                  <div className="chat-message-bot rounded-2xl rounded-tl-sm px-4 py-3 text-sm text-white border border-white/10 max-w-[85%]">
                    {welcomeMsg}
                  </div>
                  <div className="flex flex-wrap gap-2">
                    {quickQuestions.map((q, i) => (
                      <button
                        key={i}
                        onClick={() => sendMessage(q)}
                        className="text-xs px-3 py-1.5 rounded-full bg-crimson/10 border border-crimson/20
                          text-crimson hover:bg-crimson/20 transition-colors text-left"
                      >
                        {q}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* Message list */}
              {messages.map((msg) => {
                const isJaanuStory =
                  msg.role === 'bot' &&
                  (msg.faqId === 'about-2' || String(msg.text || '').includes("Jaanu comes from 'Jaan'"));
                return (
                <motion.div
                  key={msg.id}
                  initial={reduced ? { opacity: 0 } : { opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.gentle}
                  className={`flex ${msg.role === 'user' ? 'justify-end' : 'justify-start items-start gap-2'}`}
                >
                  {msg.role === 'bot' && (
                    <div className="flex flex-col items-center gap-1 pt-1 flex-shrink-0">
                      <div className="w-6 h-6 rounded-full bg-gradient-to-br from-crimson to-rose-700 flex items-center justify-center">
                        <span className="text-white font-bold text-[11px] font-serif">J</span>
                      </div>
                      {isJaanuStory && (
                        <Heart
                          data-testid="jaanu-story-heart"
                          className="w-3 h-3 text-crimson fill-crimson motion-safe:animate-pulse"
                          aria-hidden="true"
                        />
                      )}
                    </div>
                  )}
                  <div className={`max-w-[85%] space-y-1.5 ${msg.role === 'user' ? '' : ''}`}>
                    <div
                      title={msg.answerShort || undefined}
                      className={`rounded-2xl px-4 py-2.5 text-sm leading-relaxed ${
                        msg.role === 'user'
                          ? 'chat-message-user text-white rounded-br-sm border border-crimson/30'
                          : msg.source === 'emergency'
                            ? 'bg-red-900/40 border border-red-500/30 text-white rounded-tl-sm'
                            : 'chat-message-bot text-white rounded-tl-sm border border-white/10'
                      }`}
                    >
                      <div>{renderMarkdownLite(msg.text)}</div>
                    </div>

                    {/* Timestamp */}
                    <div className={`text-[10px] text-white/30 px-1 ${msg.role === 'user' ? 'text-right' : ''}`}>
                      {formatTime(msg.ts)}
                      {msg.source && msg.role === 'bot' && (
                        <span className="ml-1.5 text-white/20">
                          {msg.source === 'personal' ? 'â€¢ from your data' :
                           msg.source === 'faq' ? 'â€¢ FAQ' :
                           msg.source === 'ai' ? 'â€¢ AI' :
                           msg.source === 'emergency' ? 'â€¢ emergency' : ''}
                        </span>
                      )}
                    </div>

                    {/* Action chips */}
                    {msg.actions?.length > 0 && (
                      <div className="flex flex-wrap gap-1.5 pt-1">
                        {msg.actions.map((a, i) => (
                          <button
                            key={i}
                            onClick={() => handleAction(a.route)}
                            className="inline-flex items-center gap-1 text-xs px-2.5 py-1 rounded-full
                              bg-crimson/15 border border-crimson/25 text-crimson hover:bg-crimson/25 transition-colors"
                          >
                            {a.label}
                            <ChevronRight className="w-3 h-3" />
                          </button>
                        ))}
                      </div>
                    )}

                    {/* Suggestions */}
                    {msg.suggestions?.length > 0 && msg.role === 'bot' && (
                      <div className="flex flex-wrap gap-1.5 pt-1">
                        {msg.suggestions.map((s, i) => (
                          <button
                            key={i}
                            onClick={() => sendMessage(s)}
                            className="text-[11px] px-2.5 py-1 rounded-full bg-white/5 border border-white/10
                              text-white/60 hover:text-white hover:bg-white/10 transition-colors text-left"
                          >
                            {s}
                          </button>
                        ))}
                      </div>
                    )}

                    {/* Feedback + Copy + Retry (bot only) */}
                    {msg.role === 'bot' && msg.source !== 'error' && (
                      <div className="flex items-center gap-1 pt-0.5">
                        <button
                          onClick={() => handleFeedback(msg.id, true)}
                          className={`p-1 rounded transition-colors ${
                            msg.feedback === true ? 'text-emerald-400' : 'text-white/20 hover:text-white/50'
                          }`}
                          aria-label="Helpful"
                          title="Helpful"
                        >
                          <ThumbsUp className="w-3.5 h-3.5" />
                        </button>
                        <button
                          onClick={() => handleFeedback(msg.id, false)}
                          className={`p-1 rounded transition-colors ${
                            msg.feedback === false ? 'text-red-400' : 'text-white/20 hover:text-white/50'
                          }`}
                          aria-label="Not helpful"
                          title="Not helpful"
                        >
                          <ThumbsDown className="w-3.5 h-3.5" />
                        </button>
                        <button
                          onClick={() => handleCopy(msg.text)}
                          className="p-1 rounded text-white/20 hover:text-white/50 transition-colors"
                          aria-label="Copy"
                          title="Copy"
                        >
                          <Copy className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    )}

                    {/* Retry on error */}
                    {msg.canRetry && (
                      <button
                        onClick={() => handleRetry(msg.id, msg.retryText)}
                        className="inline-flex items-center gap-1 text-xs text-crimson hover:text-crimson/80 transition-colors pt-1"
                      >
                        <RotateCcw className="w-3 h-3" /> Retry
                      </button>
                    )}
                  </div>
                </motion.div>
                );
              })}

              {/* Typing indicator */}
              {sending && (
                <div className="flex justify-start">
                  <div className="bg-white/5 rounded-2xl rounded-tl-sm px-4 py-3 flex items-center gap-1.5">
                    <span className="w-2 h-2 bg-white/40 rounded-full motion-safe:animate-bounce" style={{ animationDelay: '0ms' }} />
                    <span className="w-2 h-2 bg-white/40 rounded-full motion-safe:animate-bounce" style={{ animationDelay: '150ms' }} />
                    <span className="w-2 h-2 bg-white/40 rounded-full motion-safe:animate-bounce" style={{ animationDelay: '300ms' }} />
                  </div>
                </div>
              )}
            </div>

            {/* Input */}
            <form onSubmit={handleSubmit} className="border-t border-white/10 p-3 bg-black/10">
              <div className="flex items-end gap-2">
                <div className="flex-1 relative">
                  <textarea
                    ref={inputRef}
                    value={input}
                    onChange={(e) => setInput(e.target.value.slice(0, MAX_MSG_LEN))}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && !e.shiftKey) {
                        e.preventDefault();
                        handleSubmit(e);
                      }
                    }}
                    placeholder="Ask Jaanu anything..."
                    rows={1}
                    maxLength={MAX_MSG_LEN}
                    disabled={sending}
                    className="w-full bg-white/5 border border-white/10 rounded-xl px-4 py-2.5 text-sm text-white
                      placeholder:text-white/30 resize-none focus:outline-none focus:border-crimson/40
                      disabled:opacity-50 transition-colors"
                    aria-label="Type your message"
                  />
                  {input.length > 400 && (
                    <span className="absolute bottom-1 right-2 text-[10px] text-white/30">
                      {input.length}/{MAX_MSG_LEN}
                    </span>
                  )}
                </div>
                <button
                  type="submit"
                  disabled={!input.trim() || sending}
                  className="p-2.5 rounded-xl bg-crimson/20 text-crimson hover:bg-crimson/30
                    disabled:opacity-30 disabled:cursor-not-allowed transition-colors flex-shrink-0"
                  aria-label="Send message"
                >
                  <Send className="w-4 h-4" />
                </button>
              </div>
            </form>
          </motion.div>
        )}
      </AnimatePresence>
    </>
  );
};

