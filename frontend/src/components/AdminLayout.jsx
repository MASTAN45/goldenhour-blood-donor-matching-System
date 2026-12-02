import { Outlet, NavLink, Link, useLocation } from 'react-router-dom';
import { useState, useEffect } from 'react';
import {
  BarChart3, Building2, Users, Droplet, Mail,
  ShieldAlert, UserCircle2, Heart, Upload, MessageCircle
} from 'lucide-react';
import { motion, AnimatePresence } from 'framer-motion';
import { AccountBlock } from './AccountBlock';
import { AuroraBackground } from './AuroraBackground';
import { admin } from '../lib/api';
import { JaanuWidget } from './chat/JaanuWidget';
import { SPRINGS, DURATIONS, EASINGS, useReducedMotionSafe, getPageTransition } from '../motion';

export const AdminLayout = () => {
  const [mobileAccountOpen, setMobileAccountOpen] = useState(false);
  const [pendingHospitalsCount, setPendingHospitalsCount] = useState(0);
  const location = useLocation();
  const reduced = useReducedMotionSafe();
  const pageVariants = getPageTransition(reduced);

  useEffect(() => {
    let mounted = true;
    const fetchPending = async () => {
      try {
        const stats = await admin.getStats();
        if (mounted && stats && typeof stats.pendingHospitals === 'number') {
          setPendingHospitalsCount(stats.pendingHospitals);
        }
      } catch (e) {
        // Silently fail badge update if error
      }
    };
    fetchPending();
    const interval = setInterval(fetchPending, 30000);
    return () => {
      mounted = false;
      clearInterval(interval);
    };
  }, []);

  const adminNavLinks = [
    { to: '/admin', icon: BarChart3, label: 'Overview', end: true },
    {
      to: '/admin/hospitals',
      icon: Building2,
      label: 'Hospitals',
      badge: pendingHospitalsCount > 0 ? pendingHospitalsCount : null
    },
    { to: '/admin/donors', icon: Users, label: 'Donors' },
    { to: '/admin/requests', icon: Droplet, label: 'Requests' },
    { to: '/admin/import', icon: Upload, label: 'CSV Import' },
    { to: '/admin/email', icon: Mail, label: 'Email' },
    { to: '/admin/audit', icon: ShieldAlert, label: 'Audit Logs' },
    { to: '/admin/chat', icon: MessageCircle, label: 'Jaanu' },
  ];

  const mobileBottomLinks = [
    { to: '/admin', icon: BarChart3, label: 'Overview', end: true },
    {
      to: '/admin/hospitals',
      icon: Building2,
      label: 'Hospitals',
      badge: pendingHospitalsCount > 0 ? pendingHospitalsCount : null
    },
    { to: '/admin/donors', icon: Users, label: 'Donors' },
    { to: '/admin/requests', icon: Droplet, label: 'Requests' },
  ];

  return (
    <div className="min-h-screen">
      <AuroraBackground />

      {/* Desktop Left Sidebar */}
      <aside className="hidden md:flex fixed left-0 top-0 h-full w-64 glass border-r border-white/10 flex-col p-6 z-40 justify-between">
        <div className="flex flex-col flex-1 min-h-0">
          <Link to="/admin" className="flex items-center gap-3 mb-8 hover:opacity-80 transition-opacity">
            <div className="relative">
              <Droplet className="w-8 h-8 text-crimson fill-crimson" />
              <Heart className="w-4 h-4 text-white absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2" />
            </div>
            <div className="flex flex-col">
              <span className="text-xl font-bold tracking-tight text-white leading-none">GoldenHour</span>
              <span className="text-xs text-gold font-medium uppercase tracking-wider mt-1">Admin Console</span>
            </div>
          </Link>

          <nav className="flex-1 space-y-2 overflow-y-auto pr-1" aria-label="Admin Navigation">
            {adminNavLinks.map(link => (
              <NavLink
                key={link.to}
                to={link.to}
                end={link.end}
                className={({ isActive }) =>
                  `relative flex items-center justify-between px-4 py-3 rounded-2xl transition-colors duration-150 ${
                    isActive ? 'text-white font-medium' : 'text-white/60 hover:text-white hover:bg-white/5'
                  }`
                }
              >
                {({ isActive }) => (
                  <>
                    {isActive && (
                      <motion.span
                        layoutId={reduced ? undefined : 'gh-admin-active-pill'}
                        transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
                        className="absolute inset-0 rounded-2xl bg-white/10 -z-10"
                      />
                    )}
                    <div className="flex items-center gap-3">
                      <link.icon className="w-5 h-5 flex-shrink-0" />
                      <span>{link.label}</span>
                    </div>
                    {link.badge ? (
                      <span className="px-2 py-0.5 text-xs font-bold rounded-full bg-crimson text-white">
                        {link.badge}
                      </span>
                    ) : null}
                  </>
                )}
              </NavLink>
            ))}
          </nav>
        </div>

        {/* Unified Account Block at bottom of sidebar */}
        <div className="pt-4 border-t border-white/10 mt-auto">
          <AccountBlock />
        </div>
      </aside>

      {/* Mobile Top Bar */}
      <header className="md:hidden fixed top-0 left-0 right-0 glass border-b border-white/10 z-40 flex items-center justify-between px-5 py-3">
        <Link to="/admin" className="flex items-center gap-2">
          <Droplet className="w-6 h-6 text-crimson fill-crimson" />
          <span className="font-bold text-lg text-white">GoldenHour Admin</span>
        </Link>
        {pendingHospitalsCount > 0 && (
          <Link
            to="/admin/hospitals"
            className="flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-crimson/20 border border-crimson/30 text-crimson text-xs font-semibold"
          >
            <Building2 className="w-3.5 h-3.5" />
            <span>{pendingHospitalsCount} pending</span>
          </Link>
        )}
      </header>

      {/* Mobile Bottom Navigation */}
      <nav className="md:hidden fixed bottom-0 left-0 right-0 glass border-t border-white/10 z-40 backdrop-blur-xl">
        <div className="flex justify-around items-center p-2">
          {mobileBottomLinks.map(link => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.end}
              className={({ isActive }) =>
                `relative flex flex-col items-center gap-1 px-3 py-1.5 rounded-2xl transition-colors ${
                  isActive ? 'text-white font-medium' : 'text-white/60 hover:text-white'
                }`
              }
            >
              <div className="relative">
                <link.icon className="w-5 h-5" />
                {link.badge ? (
                  <span className="absolute -top-1 -right-2 px-1.5 py-0.2 text-[10px] font-bold rounded-full bg-crimson text-white">
                    {link.badge}
                  </span>
                ) : null}
              </div>
              <span className="text-[11px]">{link.label}</span>
            </NavLink>
          ))}

          {/* Account Tab opens bottom sheet */}
          <button
            type="button"
            onClick={() => setMobileAccountOpen(true)}
            aria-label="Open admin account menu"
            className={`flex flex-col items-center gap-1 px-3 py-1.5 rounded-2xl transition-colors ${
              mobileAccountOpen ? 'text-gold font-medium' : 'text-white/60 hover:text-white'
            }`}
          >
            <UserCircle2 className="w-5 h-5" />
            <span className="text-[11px]">Account</span>
          </button>
        </div>
      </nav>

      {/* Mobile Bottom Sheet Modal */}
      <AnimatePresence>
        {mobileAccountOpen && (
          <div className="md:hidden fixed inset-0 z-50 flex items-end">
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setMobileAccountOpen(false)}
              className="fixed inset-0 bg-black/60 backdrop-blur-sm"
            />
            <motion.div
              initial={reduced ? { opacity: 0 } : { y: '100%' }}
              animate={reduced ? { opacity: 1 } : { y: 0 }}
              exit={reduced ? { opacity: 0 } : { y: '100%' }}
              transition={reduced ? { duration: DURATIONS.reduced } : { duration: DURATIONS.base, ease: EASINGS.standard }}
              className="relative w-full z-10"
            >
              <AccountBlock
                isMobileSheet
                onCloseMobile={() => setMobileAccountOpen(false)}
              />
            </motion.div>
          </div>
        )}
      </AnimatePresence>

      {/* Main Content Area */}
      <main className="md:ml-64 pt-16 md:pt-6 pb-24 md:pb-6 p-4 md:p-8">
        <motion.div
          key={location.pathname}
          initial={pageVariants.initial}
          animate={pageVariants.animate}
        >
          <Outlet />
        </motion.div>
      </main>

      <JaanuWidget />
    </div>
  );
};
