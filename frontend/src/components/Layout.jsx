import { Outlet, NavLink, Link, useLocation } from 'react-router-dom';
import { useState } from 'react';
import {
  Home, MapPin, ListChecks, Droplet, PlusCircle,
  Building2, HelpCircle, FileText, UserCircle2
} from 'lucide-react';
import { motion, AnimatePresence } from 'framer-motion';
import { useAuth } from '../context/AuthContext';
import { AccountBlock } from './AccountBlock';
import { AuroraBackground } from './AuroraBackground';
import { JaanuWidget } from './chat/JaanuWidget';
import { SPRINGS, DURATIONS, EASINGS, useReducedMotionSafe, getPageTransition } from '../motion';

export const Layout = () => {
  const { user } = useAuth();
  const [mobileAccountOpen, setMobileAccountOpen] = useState(false);
  const location = useLocation();
  const reduced = useReducedMotionSafe();
  const pageVariants = getPageTransition(reduced);

  const donorSidebarLinks = [
    { to: '/donor', icon: Home, label: 'Home' },
    { to: '/donor/nearby', icon: MapPin, label: 'Nearby' },
    { to: '/donor/responses', icon: ListChecks, label: 'My Responses' },
  ];

  const hospitalSidebarLinks = [
    { to: '/hospital', icon: Home, label: 'Home' },
    { to: '/hospital/create', icon: PlusCircle, label: 'New Request' },
    { to: '/hospital/history', icon: Building2, label: 'History' },
  ];

  const donorBottomLinks = [
    { to: '/donor', icon: Home, label: 'Home' },
    { to: '/donor/nearby', icon: MapPin, label: 'Nearby' },
    { to: '/donor/responses', icon: ListChecks, label: 'Responses' },
    { to: '/eligibility', icon: FileText, label: 'Eligibility' },
  ];

  const hospitalBottomLinks = [
    { to: '/hospital', icon: Home, label: 'Home' },
    { to: '/hospital/create', icon: PlusCircle, label: 'New Request' },
    { to: '/hospital/history', icon: Building2, label: 'History' },
    { to: '/faq', icon: HelpCircle, label: 'FAQ' },
  ];

  const isDonor = user?.role === 'DONOR';
  const sidebarLinks = isDonor ? donorSidebarLinks : hospitalSidebarLinks;
  const bottomLinks = isDonor ? donorBottomLinks : hospitalBottomLinks;
  const homeLink = isDonor ? '/donor' : '/hospital';

  return (
    <div className="min-h-screen">
      <AuroraBackground />

      {/* Desktop Sidebar */}
      <aside className="hidden md:flex fixed left-0 top-0 h-full w-64 glass border-r border-white/10 flex-col p-6 z-40 justify-between">
        <div className="flex flex-col flex-1 min-h-0">
          <Link to={homeLink} className="flex items-center gap-3 mb-8 hover:opacity-80 transition-opacity">
            <Droplet className="w-8 h-8 text-crimson fill-crimson" />
            <span className="text-xl font-bold tracking-tight">GoldenHour</span>
          </Link>

          <nav className="flex-1 space-y-2 overflow-y-auto pr-1">
            {sidebarLinks.map(link => (
              <NavLink
                key={link.to}
                to={link.to}
                end={link.to === '/donor' || link.to === '/hospital'}
                className={({ isActive }) =>
                  `relative flex items-center gap-3 px-4 py-3 rounded-2xl transition-colors duration-150 ${
                    isActive ? 'text-white font-medium' : 'text-white/60 hover:text-white hover:bg-white/5'
                  }`
                }
              >
                {({ isActive }) => (
                  <>
                    {isActive && (
                      <motion.span
                        layoutId={reduced ? undefined : 'gh-sidebar-active-pill'}
                        transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
                        className="absolute inset-0 rounded-2xl bg-white/10 -z-10"
                      />
                    )}
                    <link.icon className="w-5 h-5 flex-shrink-0" />
                    <span>{link.label}</span>
                  </>
                )}
              </NavLink>
            ))}

            <div className="pt-4 border-t border-white/10 space-y-2">
              <NavLink
                to="/faq"
                className={({ isActive }) =>
                  `relative flex items-center gap-3 px-4 py-3 rounded-2xl transition-colors duration-150 ${
                    isActive ? 'text-white font-medium' : 'text-white/60 hover:text-white hover:bg-white/5'
                  }`
                }
              >
                {({ isActive }) => (
                  <>
                    {isActive && (
                      <motion.span
                        layoutId={reduced ? undefined : 'gh-sidebar-active-pill'}
                        transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
                        className="absolute inset-0 rounded-2xl bg-white/10 -z-10"
                      />
                    )}
                    <HelpCircle className="w-5 h-5 flex-shrink-0" />
                    <span>FAQ</span>
                  </>
                )}
              </NavLink>
              <NavLink
                to="/eligibility"
                className={({ isActive }) =>
                  `relative flex items-center gap-3 px-4 py-3 rounded-2xl transition-colors duration-150 ${
                    isActive ? 'text-white font-medium' : 'text-white/60 hover:text-white hover:bg-white/5'
                  }`
                }
              >
                {({ isActive }) => (
                  <>
                    {isActive && (
                      <motion.span
                        layoutId={reduced ? undefined : 'gh-sidebar-active-pill'}
                        transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
                        className="absolute inset-0 rounded-2xl bg-white/10 -z-10"
                      />
                    )}
                    <FileText className="w-5 h-5 flex-shrink-0" />
                    <span>Eligibility</span>
                  </>
                )}
              </NavLink>
            </div>
          </nav>
        </div>

        {/* Unified Account Block at bottom of sidebar */}
        <div className="pt-4 border-t border-white/10 mt-auto">
          <AccountBlock />
        </div>
      </aside>

      {/* Mobile Top Bar (clean, brand only, NO dropdown) */}
      <header className="md:hidden fixed top-0 left-0 right-0 glass border-b border-white/10 z-40 flex items-center justify-between px-5 py-3">
        <Link to={homeLink} className="flex items-center gap-2">
          <Droplet className="w-6 h-6 text-crimson fill-crimson" />
          <span className="font-bold text-lg">GoldenHour</span>
        </Link>
      </header>

      {/* Mobile Bottom Nav */}
      <nav className="md:hidden fixed bottom-0 left-0 right-0 glass border-t border-white/10 z-40 backdrop-blur-xl">
        <div className="flex justify-around items-center p-2">
          {bottomLinks.map(link => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.to === '/donor' || link.to === '/hospital'}
              className={({ isActive }) =>
                `flex flex-col items-center gap-1 px-3 py-1.5 rounded-2xl transition-colors ${
                  isActive ? 'text-white font-medium' : 'text-white/60 hover:text-white'
                }`
              }
            >
              <link.icon className="w-5 h-5" />
              <span className="text-[11px]">{link.label}</span>
            </NavLink>
          ))}

          {/* 5th Tab: Account opens Bottom Sheet */}
          <button
            type="button"
            onClick={() => setMobileAccountOpen(true)}
            aria-label="Open account menu"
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

      {/* Main Content (free top right) */}
      <main className="md:ml-64 pt-16 md:pt-6 pb-24 md:pb-6 p-6">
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
