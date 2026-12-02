import { createContext, useContext, useState } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { X, CheckCircle, AlertCircle, Info } from 'lucide-react';
import { getToastArcVariants, useReducedMotionSafe } from '../motion';

const ToastContext = createContext(null);

export const useToast = () => useContext(ToastContext);

export const ToastProvider = ({ children }) => {
  const [toasts, setToasts] = useState([]);
  const reduced = useReducedMotionSafe();
  const toastVariants = getToastArcVariants(reduced);

  const toast = (message, type = 'info', customId = null) => {
    const id = customId || Date.now();

    if (customId) {
      setToasts((prev) => prev.filter((t) => t.id !== customId));
    }

    setToasts((prev) => [...prev, { id, message, type }]);
    setTimeout(() => setToasts((prev) => prev.filter((t) => t.id !== id)), 5000);
  };

  const remove = (id) => setToasts((prev) => prev.filter((t) => t.id !== id));

  return (
    <ToastContext.Provider value={toast}>
      {children}
      <div className="fixed bottom-4 right-4 z-50 space-y-2 pointer-events-none">
        <AnimatePresence>
          {toasts.map((t) => (
            <motion.div
              key={t.id}
              initial={toastVariants.initial}
              animate={toastVariants.animate}
              exit={toastVariants.exit}
              className={`pointer-events-auto glass p-4 rounded-2xl min-w-64 flex items-center gap-3 shadow-xl ${
                t.type === 'success' ? 'border-teal/50' : t.type === 'error' ? 'border-crimson/50' : ''
              }`}
            >
              {t.type === 'success' && <CheckCircle className="w-5 h-5 text-teal flex-shrink-0" />}
              {t.type === 'error' && <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0" />}
              {t.type === 'info' && <Info className="w-5 h-5 text-gold flex-shrink-0" />}
              <p className="flex-1 text-sm">{t.message}</p>
              <button
                type="button"
                onClick={() => remove(t.id)}
                className="opacity-50 hover:opacity-100 transition-opacity"
                aria-label="Dismiss notification"
              >
                <X className="w-4 h-4" />
              </button>
            </motion.div>
          ))}
        </AnimatePresence>
      </div>
    </ToastContext.Provider>
  );
};
