import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { motion, AnimatePresence } from 'framer-motion';
import { Heart, MapPin, TrendingUp, AlertCircle, RefreshCw, Calendar, HelpCircle, Navigation, Phone, AlertTriangle } from 'lucide-react';
import { donor, requests } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { formatDistance } from '../../lib/utils';
import { getUrgencyStyle } from '../../lib/theme';
import { formatBloodGroup } from '../../utils/bloodGroup';
import { OnboardingChecklist } from '../../components/donor/OnboardingChecklist';
import { EligibilityFixModal } from '../../components/donor/EligibilityFixModal';
import {
  CountUpNumber,
  BloodDropGauge,
  getModalBackdropVariants,
  getModalLiftVariants,
  getListItemVariants,
  useReducedMotionSafe,
  usePageVisible,
  SPRINGS,
  DURATIONS,
  EASINGS,
} from '../../motion';

export const DonorDashboard = () => {
  const [profile, setProfile] = useState(null);
  const [donorProfile, setDonorProfile] = useState(null);
  const [nearby, setNearby] = useState([]);
  const [fixModal, setFixModal] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [withdrawing, setWithdrawing] = useState(false);
  const [showWithdrawConfirm, setShowWithdrawConfirm] = useState(false);
  const [now, setNow] = useState(Date.now());
  const toast = useToast();
  const reduced = useReducedMotionSafe();
  const pageVisible = usePageVisible();
  const backdropVariants = getModalBackdropVariants(reduced);
  const modalLiftVariants = getModalLiftVariants(reduced);

  useEffect(() => {
    const interval = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(interval);
  }, []);

  useEffect(() => {
    loadData();
  }, []);

  const loadData = async () => {
    try {
      setError(null);
      const p = await donor.getMe();
      setProfile(p);
      try {
        const dp = await donor.getProfile();
        setDonorProfile(dp);
      } catch {}
      try {
        const n = await donor.getNearbyRequests();
        setNearby(n.slice(0, 3));
      } catch (nearbyErr) {
        setNearby([]);
      }
      setLoading(false);
    } catch (err) {
      setError(err);
      setLoading(false);
    }
  };

  const handleWithdraw = async () => {
    if (!donorProfile?.activeCommitment) return;
    setWithdrawing(true);
    try {
      await requests.withdraw(donorProfile.activeCommitment.requestId);
      toast('You withdrew from the request. Your reliability score was reduced by 3 points.', 'info', 'withdraw-success');
      setShowWithdrawConfirm(false);
      await loadData();
    } catch (err) {
      toast('Failed to withdraw', 'error', 'withdraw-error');
    } finally {
      setWithdrawing(false);
    }
  };

  const toggleAvailability = async () => {
    try {
      await donor.updateAvailability(!profile.available);
      const updated = await donor.getMe();
      setProfile(updated);
      toast(updated.available ? 'Alerts enabled' : 'Alerts paused', 'success', 'availability-toggle');
    } catch (err) {
      toast('Failed to update availability', 'error', 'availability-error');
    }
  };

  const confirmHealthDeclaration = async () => {
    try {
      await donor.updateHealthDeclaration(true);
      toast('Health declaration confirmed', 'success', 'health-confirm-success');
      await loadData();
    } catch (err) {
      toast('Failed to confirm health declaration', 'error', 'health-confirm-error');
    }
  };

  const handleFixSuccess = async () => {
    setFixModal(null);
    toast('Profile updated', 'success', 'profile-update');
    await loadData();
  };

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="skeleton w-64 h-12" />
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {[1, 2, 3].map(i => <div key={i} className="skeleton h-32" />)}
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="glass p-12 rounded-4xl text-center">
        <AlertCircle className="w-16 h-16 text-crimson mx-auto mb-4" />
        <h2 className="text-2xl font-bold mb-2">Error Loading Dashboard</h2>
        <p className="text-white/80 mb-6">{error.message}</p>
        <button onClick={loadData} className="btn-primary flex items-center gap-2 mx-auto">
          <RefreshCw className="w-5 h-5" />
          Retry
        </button>
      </div>
    );
  }

  if (!profile) {
    return (
      <div className="glass p-12 rounded-4xl text-center">
        <p className="text-white/60">No profile data available</p>
      </div>
    );
  }

  const getNextDonationInfo = () => {
    if (!profile.lastDonationDate) return null;
    const lastDate = new Date(profile.lastDonationDate);
    const today = new Date();
    const cooldownDays = profile.gender === 'FEMALE' ? 120 : 90;
    const nextDate = new Date(lastDate);
    nextDate.setDate(nextDate.getDate() + cooldownDays);
    const daysSince = Math.floor((today - lastDate) / (1000 * 60 * 60 * 24));
    const daysRemaining = Math.max(0, cooldownDays - daysSince);
    const progress = Math.min(100, (daysSince / cooldownDays) * 100);
    return { nextDate, daysRemaining, progress, canDonate: daysRemaining === 0 };
  };

  const nextDonation = getNextDonationInfo();

  const stats = [
    { label: 'Blood Group', value: formatBloodGroup(profile.bloodGroup), numericValue: null, icon: Heart, color: 'crimson' },
    { label: 'Reliability', value: `${profile.reliabilityScore || 100}%`, numericValue: profile.reliabilityScore || 100, suffix: '%', icon: TrendingUp, color: 'teal' },
    { label: 'Location', value: profile.locationConsent ? (profile.city || 'Location shared') : 'Not shared', numericValue: null, icon: MapPin, color: 'gold' }
  ];

  return (
    <div className="space-y-6">
      <motion.div
        initial={{ opacity: 0, y: reduced ? 0 : -12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.base, ease: EASINGS.standard }}
        className="flex items-center justify-between"
      >
        <div>
          <h1 className="text-4xl font-bold mb-2">Welcome, {profile.fullName.split(' ')[0]}</h1>
          {/* Factual status */}
          <motion.p
            key={`${profile.eligibleNow}-${profile.available}-${profile.locationConsent}`}
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.fast, ease: EASINGS.standard }}
            className="text-white/80"
          >
            {profile.eligibleNow && profile.available && profile.locationConsent 
              ? `You are eligible to donate. Alerts are on within ${profile.alertRadiusKm || 25} km.`
              : !profile.healthDeclarationOk
              ? 'Alerts are not active because your health declaration is not confirmed.'
              : !profile.eligibleNow && profile.nextEligibleDate
              ? `Your next donation is possible from ${new Date(profile.nextEligibleDate).toLocaleDateString()} (${Math.ceil((new Date(profile.nextEligibleDate) - new Date()) / (1000 * 60 * 60 * 24))} days). We will email you then.`
              : !profile.available
              ? 'Alerts are paused.'
              : 'Complete your profile to receive alerts.'}
          </motion.p>
        </div>
      </motion.div>

      {!profile.healthDeclarationOk && (
        <div className="glass p-4 rounded-2xl border border-gold/30 bg-gold/10 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <p className="text-sm font-semibold text-white">Health declaration required</p>
            <p className="text-xs text-white/70">Confirm health criteria to activate emergency alert notifications</p>
          </div>
          <button
            onClick={confirmHealthDeclaration}
            className="btn-primary text-xs whitespace-nowrap min-h-[40px] px-4"
          >
            Confirm health declaration
          </button>
        </div>
      )}

      {/* Separate alerts switch - D requirement */}
      <div className="glass p-6 rounded-3xl">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="font-bold mb-1">Receive Urgent Alerts</h3>
            <p className="text-sm text-white/60">
              {profile.available ? 'You will receive notifications for urgent blood requests' : 'Alerts are paused'}
            </p>
          </div>
          <motion.button
            type="button"
            onClick={toggleAvailability}
            role="switch"
            aria-checked={Boolean(profile.available)}
            className={`inline-flex items-center gap-2.5 px-4 py-2 rounded-3xl font-semibold transition-colors min-h-[44px] ${
              profile.available ? 'bg-gold text-midnight' : 'glass hover:bg-white/10 text-white'
            }`}
            whileTap={reduced ? undefined : { scaleX: 1.06, scaleY: 0.94 }}
            transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.squash}
          >
            <motion.span
              aria-hidden="true"
              animate={reduced ? undefined : { x: profile.available ? 2 : -2 }}
              transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.squash}
              className={`w-3.5 h-3.5 rounded-full ${profile.available ? 'bg-midnight' : 'bg-white/50'}`}
            />
            <span>{profile.available ? 'On' : 'Off'}</span>
          </motion.button>
        </div>
      </div>

      <OnboardingChecklist 
        profile={profile} 
        onFix={(type) => setFixModal(type)}
        onDismiss={() => {}}
      />

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        {stats.map((stat, i) => {
          const itemVariants = getListItemVariants(i, reduced);
          return (
          <motion.div
            key={stat.label}
            initial={itemVariants.initial}
            animate={itemVariants.animate}
            className="glass p-6 rounded-3xl"
          >
            <div className="flex items-center gap-3 mb-3">
              <div className={`p-3 rounded-full bg-${stat.color}/20`}>
                <stat.icon className={`w-6 h-6 text-${stat.color}`} />
              </div>
              <p className="text-white/60">{stat.label}</p>
            </div>
            <p className="text-3xl font-bold font-sora">
              {stat.numericValue !== null && stat.numericValue !== undefined ? (
                <CountUpNumber value={stat.numericValue} suffix={stat.suffix || ''} />
              ) : (
                stat.value
              )}
            </p>
          </motion.div>
          );
        })}
      </div>

      {donorProfile?.activeCommitment && (
        <motion.div
          initial={{ opacity: 0, y: reduced ? 0 : 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.base, ease: EASINGS.standard }}
          className="glass p-6 rounded-3xl border-2 border-crimson/40 glow-crimson"
        >
          <div className="flex items-start justify-between mb-4">
            <div className="flex items-center gap-3">
              <div className={`p-3 rounded-full bg-crimson/20 ${!reduced && pageVisible ? 'motion-safe:animate-pulse' : ''}`}>
                <Heart className="w-6 h-6 text-crimson" />
              </div>
              <div>
                <h2 className="text-xl font-bold">Active Commitment</h2>
                <p className="text-sm text-white/80">
                  You are committed to a donation at {donorProfile.activeCommitment.hospitalName}. New alerts are paused until it is completed or withdrawn.
                </p>
              </div>
            </div>
          </div>

          <div className="space-y-4">
            <div>
              <h3 className="font-bold text-lg mb-1">{donorProfile.activeCommitment.hospitalName}</h3>
              <p className="text-sm text-white/60">
                Accepted {new Date(donorProfile.activeCommitment.acceptedAt).toLocaleString()}
              </p>
            </div>

            {(() => {
              const deadline = new Date(donorProfile.activeCommitment.reachDeadline);
              const remaining = deadline.getTime() - now;
              const expired = remaining <= 0;
              const minutes = Math.floor(remaining / 60000);
              const seconds = Math.floor((remaining % 60000) / 1000);
              const countdown = expired ? null : `${minutes}:${seconds.toString().padStart(2, '0')}`;

              return expired ? (
                <div className="p-4 rounded-2xl bg-gold/10 border border-gold/30">
                  <p className="text-gold font-semibold">Time window passed. Please contact the hospital.</p>
                </div>
              ) : countdown ? (
                <div className="p-4 rounded-2xl bg-crimson/10 border border-crimson/30">
                  <div className="flex items-center justify-between">
                    <span className="text-white/80">Reach within</span>
                    <span className="text-3xl font-bold font-mono text-crimson">{countdown}</span>
                  </div>
                  <p className="text-xs text-white/60 mt-2">Deadline: {deadline.toLocaleTimeString()}</p>
                </div>
              ) : null;
            })()}

            <div className="flex gap-3">
              <a 
                href={`https://www.google.com/maps/search/${encodeURIComponent(donorProfile.activeCommitment.hospitalName)}`}
                target="_blank"
                rel="noopener noreferrer"
                className="btn-primary flex-1 flex items-center justify-center gap-2 text-sm"
              >
                <Navigation className="w-4 h-4" />
                Directions
              </a>
              <button
                onClick={() => setShowWithdrawConfirm(true)}
                className="btn-secondary flex-1 text-sm"
              >
                Withdraw
              </button>
            </div>
          </div>
        </motion.div>
      )}

      {nextDonation && (
        <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.3 }}
          className={`glass p-6 rounded-3xl ${nextDonation.canDonate ? 'border border-teal/30' : ''}`}
        >
          <div className="flex items-start justify-between mb-4">
            <div className="flex items-center gap-3">
              <div className={`p-3 rounded-full ${nextDonation.canDonate ? 'bg-teal/20' : 'bg-gold/20'}`}>
                <Calendar className={`w-6 h-6 ${nextDonation.canDonate ? 'text-teal' : 'text-gold'}`} />
              </div>
              <div>
                <h2 className="text-xl font-bold">Next Donation</h2>
                <p className="text-sm text-white/60">
                  {nextDonation.canDonate ? 'You can donate now!' : `${nextDonation.daysRemaining} days remaining`}
                </p>
              </div>
            </div>
            <Link to="/faq" className="flex items-center gap-1 text-sm text-white/60 hover:text-white transition-colors">
              <HelpCircle className="w-4 h-4" />
              <span>Can I donate today?</span>
            </Link>
          </div>

          <div className="space-y-3">
            <div className="flex justify-between text-sm">
              <span className="text-white/60">Last donation:</span>
              <span className="font-medium">{new Date(profile.lastDonationDate).toLocaleDateString()}</span>
            </div>
            <div className="flex justify-between text-sm">
              <span className="text-white/60">Next eligible date:</span>
              <span className="font-medium">{nextDonation.nextDate.toLocaleDateString()}</span>
            </div>
            
            <div className="pt-2 space-y-4">
              <BloodDropGauge
                filled={Math.min(100, Math.round(nextDonation.progress))}
                total={100}
                label="Recovery readiness progress"
              />
              <div>
                <div className="flex justify-between text-xs mb-2">
                  <span className="text-white/60">Cooldown Progress</span>
                  <span className="font-medium">{Math.round(nextDonation.progress)}%</span>
                </div>
                <div className="h-2 bg-white/10 rounded-full overflow-hidden">
                  <motion.div
                    initial={{ scaleX: 0 }}
                    animate={{ scaleX: Math.max(0, Math.min(1, nextDonation.progress / 100)) }}
                    transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.slow, ease: EASINGS.standard }}
                    style={{ transformOrigin: 'left' }}
                    className={`w-full h-full origin-left ${nextDonation.canDonate ? 'bg-teal' : 'bg-gold'}`}
                  />
                </div>
              </div>
            </div>
          </div>
        </motion.div>
      )}

      {nearby.length > 0 && (
        <div>
          <h2 className="text-2xl font-bold mb-4">Nearby Requests</h2>
          <div className="space-y-4">
            {nearby.map(req => {
              const reqStyle = getUrgencyStyle(req.urgency);
              return (
              <motion.div key={req.requestId} initial={{ opacity: 0, x: -20 }} animate={{ opacity: 1, x: 0 }}
                className={`glass p-6 rounded-3xl border ${reqStyle.border}`}
              >
                <div className="flex items-start justify-between">
                  <div className="flex-1">
                    <div className="flex items-center gap-3 mb-2">
                      <div className={`w-12 h-12 rounded-full ${reqStyle.gradientSubtle} flex items-center justify-center font-bold text-lg`}>
                        {formatBloodGroup(req.bloodGroup)}
                      </div>
                      <div>
                        <h3 className="font-bold">{req.hospitalName}</h3>
                        <p className="text-sm text-white/60">{formatDistance(req.distanceKm)} away</p>
                      </div>
                    </div>
                    <p className="text-sm text-white/80">{req.unitsNeeded} units • {req.urgency}</p>
                  </div>
                  <span className={`${reqStyle.text} font-semibold uppercase text-xs`}>
                    {req.urgency}
                  </span>
                </div>
              </motion.div>
              );
            })}
          </div>
        </div>
      )}

      {fixModal && (
        <EligibilityFixModal
          type={fixModal}
          onClose={() => setFixModal(null)}
          onSuccess={handleFixSuccess}
        />
      )}

      <AnimatePresence>
        {showWithdrawConfirm && donorProfile?.activeCommitment && (
          <motion.div
            initial={backdropVariants.initial}
            animate={backdropVariants.animate}
            exit={backdropVariants.exit}
            className="fixed inset-0 bg-black/80 backdrop-blur-md flex items-center justify-center z-50 p-4"
          >
            <motion.div
              initial={modalLiftVariants.initial}
              animate={modalLiftVariants.animate}
              exit={modalLiftVariants.exit}
              className="glass p-8 rounded-4xl max-w-md w-full border border-white/15"
            >
              <AlertTriangle className="w-16 h-16 mx-auto mb-4 text-gold" />
              <h3 className="text-2xl font-bold text-center mb-4">Withdraw from this request?</h3>
              <p className="text-white/80 text-center mb-4">
                You committed to donate at {donorProfile.activeCommitment.hospitalName}. 
              </p>
              <p className="text-white/60 text-center mb-6 text-sm">
                Withdrawing will reduce your reliability score by 3 points and the hospital will look for another donor. 
                Only withdraw if you absolutely cannot reach the hospital.
              </p>
              <div className="space-y-3">
                <button 
                  onClick={() => setShowWithdrawConfirm(false)} 
                  disabled={withdrawing}
                  className="btn-primary w-full"
                >
                  Keep commitment
                </button>
                <button 
                  onClick={handleWithdraw} 
                  disabled={withdrawing}
                  className="btn-secondary w-full"
                >
                  {withdrawing ? 'Withdrawing...' : 'Yes, withdraw'}
                </button>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
};
