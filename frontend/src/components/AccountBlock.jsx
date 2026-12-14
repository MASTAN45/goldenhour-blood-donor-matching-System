import { useState, useRef, useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  User, Building2, Shield, FileText, Settings,
  HelpCircle, History, Users, LogOut, ChevronUp
} from 'lucide-react';
import { motion, AnimatePresence } from 'framer-motion';
import { useAuth } from '../context/AuthContext';
import { AppearanceControl } from './AppearanceControl';
import { donor, hospitals } from '../lib/api';
import { getDonorReadiness } from '../lib/donorStatus';
import { getPopoverUpVariants, useReducedMotionSafe } from '../motion';

export const AccountBlock = ({ isMobileSheet = false, onCloseMobile }) => {
  const { user, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const [profileData, setProfileData] = useState(null);
  const triggerRef = useRef(null);
  const menuRef = useRef(null);
  const reduced = useReducedMotionSafe();
  const popoverVariants = getPopoverUpVariants(reduced);
  const location = useLocation();

  const isDonor = user?.role === 'DONOR';
  const isHospital = user?.role === 'REQUESTER';
  const isAdmin = user?.role === 'ADMIN';

  // Load profile data once
  useEffect(() => {
    let mounted = true;
    if (isDonor) {
      donor.getProfile()
        .then(data => { if (mounted) setProfileData(data); })
        .catch(() => {});
    } else if (isHospital) {
      hospitals.getMe()
        .then(data => { if (mounted) setProfileData(data); })
        .catch(() => {});
    }
    return () => { mounted = false; };
  }, [isDonor, isHospital]);

  // Click outside listener
  useEffect(() => {
    if (!open) return;
    const handleClickOutside = (e) => {
      if (
        menuRef.current && !menuRef.current.contains(e.target) &&
        triggerRef.current && !triggerRef.current.contains(e.target)
      ) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [open]);

  // Keyboard accessibility: Esc to close, Arrow keys
  const handleKeyDown = (e) => {
    if (!open) {
      if (e.key === 'ArrowUp' || e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        setOpen(true);
      }
      return;
    }

    if (e.key === 'Escape') {
      e.preventDefault();
      setOpen(false);
      triggerRef.current?.focus();
      return;
    }

    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      const focusable = menuRef.current?.querySelectorAll('a, button');
      if (!focusable || focusable.length === 0) return;
      const index = Array.from(focusable).indexOf(document.activeElement);
      let nextIndex = 0;
      if (e.key === 'ArrowDown') {
        nextIndex = index + 1 < focusable.length ? index + 1 : 0;
      } else {
        nextIndex = index - 1 >= 0 ? index - 1 : focusable.length - 1;
      }
      focusable[nextIndex]?.focus();
    }
  };

  const handleLogout = () => {
    setOpen(false);
    if (onCloseMobile) onCloseMobile();
    logout();
  };

  const handleItemClick = () => {
    setOpen(false);
    if (onCloseMobile) onCloseMobile();
  };

  // Derive Display Name & Initials
  let displayName = 'Account';
  let initials = '?';
  let badge = null;

  if (isDonor) {
    if (profileData?.fullName?.trim()) {
      displayName = profileData.fullName.trim();
      const parts = displayName.split(/\s+/);
      initials = parts.length > 1
        ? (parts[0][0] + parts[1][0]).toUpperCase()
        : parts[0].slice(0, 2).toUpperCase();
    } else {
      displayName = 'Complete your profile';
      initials = 'D';
    }

    const bloodGroupFormatted = profileData?.bloodGroup
      ? profileData.bloodGroup.replace('_POSITIVE', '+').replace('_NEGATIVE', '-')
      : null;

    const readiness = getDonorReadiness(profileData);
    const dotColor =
      readiness.color === 'teal' ? 'bg-teal'
      : readiness.color === 'gold' ? 'bg-gold'
      : 'bg-white/30';

    badge = (
      <div className="flex items-center gap-1.5 mt-0.5">
        {bloodGroupFormatted && (
          <span className="text-xs bg-crimson/20 text-crimson px-1.5 py-0.2 rounded-md font-bold">
            {bloodGroupFormatted}
          </span>
        )}
        <span
          className={`inline-block w-2 h-2 rounded-full ${dotColor}`}
          title={readiness.label}
        />
        <span className="text-[11px] text-white/50">
          {readiness.label}
        </span>
      </div>
    );
  } else if (isHospital) {
    if (profileData?.name?.trim()) {
      displayName = profileData.name.trim();
      const parts = displayName.split(/\s+/);
      initials = parts.length > 1
        ? (parts[0][0] + parts[1][0]).toUpperCase()
        : parts[0].slice(0, 2).toUpperCase();
    } else {
      displayName = 'Hospital Account';
      initials = 'H';
    }

    const status = profileData?.status || 'PENDING';
    const statusMap = {
      VERIFIED: { label: 'Verified', cls: 'bg-teal/20 text-teal' },
      PENDING: { label: 'Pending', cls: 'bg-gold/20 text-gold' },
      REJECTED: { label: 'Rejected', cls: 'bg-crimson/20 text-crimson' },
    };
    const s = statusMap[status] || statusMap.PENDING;

    badge = (
      <span className={`text-[11px] px-2 py-0.2 rounded-full font-medium inline-block mt-0.5 ${s.cls}`}>
        {s.label}
      </span>
    );
  } else if (isAdmin) {
    displayName = 'Administrator';
    initials = 'AD';
    badge = (
      <span className="text-[11px] bg-gold/20 text-gold px-2 py-0.2 rounded-full font-medium inline-block mt-0.5">
        {user?.email || 'Admin'}
      </span>
    );
  }

  const renderMenuItems = () => {
    if (isDonor) {
      return (
        <>
          <MenuItem to="/donor/profile" icon={User} label="View & update profile" onClick={handleItemClick} />
          <MenuItem to="/donor/history" icon={History} label="Donation history" onClick={handleItemClick} />
          <MenuItem to="/donor/eligibility" icon={FileText} label="Eligibility checker" onClick={handleItemClick} />
          <MenuItem to="/donor/settings" icon={Settings} label="Notification & alert settings" onClick={handleItemClick} />
          <MenuItem to="/faq" icon={HelpCircle} label="FAQ & Support" onClick={handleItemClick} />
        </>
      );
    }
    if (isHospital) {
      return (
        <>
          <MenuItem to="/hospital/profile" icon={Building2} label="Hospital profile" onClick={handleItemClick} />
          <MenuItem to="/hospital/staff" icon={Users} label="Staff & contact persons" onClick={handleItemClick} />
          <MenuItem to="/hospital/history" icon={History} label="Request history" onClick={handleItemClick} />
          <MenuItem to="/hospital/settings" icon={Settings} label="Notification & dispatch settings" onClick={handleItemClick} />
          <MenuItem to="/faq" icon={HelpCircle} label="FAQ & Support" onClick={handleItemClick} />
        </>
      );
    }
    return (
      <>
        <MenuItem to="/admin/profile" icon={User} label="My profile" onClick={handleItemClick} />
        <MenuItem to="/admin/account" icon={Shield} label="Change password & security" onClick={handleItemClick} />
        <MenuItem to="/admin/audit" icon={History} label="Audit logs" onClick={handleItemClick} />
        <MenuItem to="/faq" icon={HelpCircle} label="Help & Support" onClick={handleItemClick} />
      </>
    );
  };

  // If used in mobile bottom sheet
  if (isMobileSheet) {
    return (
      <div className="w-full flex flex-col p-4 bg-midnight/95 backdrop-blur-2xl border-t border-white/10 rounded-t-3xl max-h-[85vh] overflow-y-auto">
        <div className="flex items-center justify-between pb-4 border-b border-white/10">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-full bg-crimson/80 flex items-center justify-center text-white font-bold text-sm flex-shrink-0 shadow-lg">
              {initials}
            </div>
            <div className="min-w-0">
              <p className="text-sm font-semibold truncate text-white">{displayName}</p>
              {badge}
            </div>
          </div>
          <button
            onClick={onCloseMobile}
            className="p-2 text-white/60 hover:text-white rounded-full bg-white/5"
            aria-label="Close menu"
          >
            ✕
          </button>
        </div>

        <div className="py-2 space-y-1">
          {renderMenuItems()}
        </div>

        <div className="pt-3 border-t border-white/10 mt-2 space-y-3">
          <AppearanceControl className="px-2" />
          <button
            onClick={handleLogout}
            className="w-full min-h-[48px] flex items-center gap-3 px-4 py-3 rounded-2xl text-sm font-medium text-crimson hover:bg-crimson/10 transition-colors"
          >
            <LogOut className="w-5 h-5 flex-shrink-0" />
            <span>Sign out</span>
          </button>
        </div>
      </div>
    );
  }

  // Desktop sidebar upward-opening popover
  return (
    <div className="relative w-full" onKeyDown={handleKeyDown}>
      {/* Upward Popover Menu */}
      <AnimatePresence>
        {open && (
          <motion.div
            ref={menuRef}
            id="account-popup-menu"
            role="menu"
            aria-label="Account options"
            initial={popoverVariants.initial}
            animate={popoverVariants.animate}
            exit={popoverVariants.exit}
            className="absolute bottom-full left-0 mb-3 w-72 glass border border-white/15 rounded-3xl shadow-2xl z-50 p-2 overflow-hidden backdrop-blur-2xl"
          >
            {/* Header info in menu */}
            <div className="px-3 py-2.5 border-b border-white/10 mb-1">
              <p className="text-xs text-white/50 font-medium uppercase tracking-wider">Signed in as</p>
              <p className="text-sm font-semibold truncate text-white mt-0.5">{displayName}</p>
              {user?.email && (
                <p className="text-xs text-white/50 truncate">{user.email}</p>
              )}
            </div>

            {/* Menu Items */}
            <div className="py-1 space-y-0.5">
              {renderMenuItems()}
            </div>

            {/* Appearance control */}
            <div className="border-t border-white/10 px-3 py-2.5 mt-1">
              <AppearanceControl />
            </div>

            {/* Sign out */}
            <div className="border-t border-white/10 pt-1 mt-1">
              <button
                type="button"
                role="menuitem"
                onClick={handleLogout}
                className="w-full flex items-center gap-3 px-3 py-2.5 rounded-xl text-sm font-medium text-crimson hover:bg-crimson/15 transition-colors focus:outline-none focus:ring-1 focus:ring-crimson"
              >
                <LogOut className="w-4 h-4 flex-shrink-0" />
                <span>Sign out</span>
              </button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Trigger Button at Bottom of Sidebar */}
      <button
        ref={triggerRef}
        type="button"
        onClick={() => setOpen(!open)}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls="account-popup-menu"
        aria-label={`Account menu for ${displayName}`}
        className={`w-full flex items-center justify-between p-2.5 rounded-2xl glass hover:bg-white/10 transition-all text-left border border-white/10 focus:outline-none focus:ring-2 focus:ring-gold/60 ${
          open ? 'bg-white/15 border-white/20' : ''
        }`}
      >
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-10 h-10 rounded-full bg-crimson/80 flex items-center justify-center text-white font-bold text-sm flex-shrink-0 shadow-md">
            {initials}
          </div>
          <div className="min-w-0 flex-1">
            <p className="text-sm font-semibold truncate text-white leading-tight">
              {displayName}
            </p>
            {badge}
          </div>
        </div>
        <ChevronUp
          className={`w-4 h-4 text-white/50 transition-transform flex-shrink-0 ml-1.5 ${
            open ? 'rotate-180 text-white' : ''
          }`}
        />
      </button>
    </div>
  );
};

const MenuItem = ({ to, icon: Icon, label, onClick }) => (
  <Link
    to={to}
    role="menuitem"
    onClick={onClick}
    className="flex items-center gap-3 px-3 py-2 rounded-xl text-sm text-white/80 hover:text-white hover:bg-white/10 transition-colors focus:outline-none focus:bg-white/15 focus:text-white"
  >
    <Icon className="w-4 h-4 text-white/60 flex-shrink-0" />
    <span className="truncate">{label}</span>
  </Link>
);
