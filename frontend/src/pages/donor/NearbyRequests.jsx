import { useState, useEffect, useRef, useMemo, useCallback, lazy, Suspense } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { X, Heart, Phone, Navigation, AlertTriangle } from 'lucide-react';
import { requests, donor } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { bloodGroupDisplay, formatDistance, timeUntil } from '../../lib/utils';
import { getUrgencyStyle, getBloodStyle } from '../../lib/theme';
import {
  EcgPulseBadge,
  SuccessMoment,
  getListItemVariants,
  getModalBackdropVariants,
  getModalLiftVariants,
  useReducedMotionSafe,
} from '../../motion';

const MapView = lazy(() => import('../../components/MapViewGL'));
const MAP_CONTAINER_STYLE = { height: '100%' };

export const NearbyRequests = () => {
  const [reqs, setReqs] = useState([]);
  const [selectedReq, setSelectedReq] = useState(null);
  const [accepting, setAccepting] = useState(false);
  const [acceptResult, setAcceptResult] = useState(null);
  const [contactData, setContactData] = useState(null);
  const [loadingContact, setLoadingContact] = useState(false);
  const [showDeclineConfirm, setShowDeclineConfirm] = useState(false);
  const [donorLocation, setDonorLocation] = useState(null);
  const [highlightedId, setHighlightedId] = useState(null);
  const [flyToId, setFlyToId] = useState(null);
  const seenAlerts = useRef(new Set());
  const toast = useToast();
  const [now, setNow] = useState(Date.now());
  const cardRefs = useRef({});
  const reduced = useReducedMotionSafe();
  const backdropVariants = getModalBackdropVariants(reduced);
  const liftVariants = getModalLiftVariants(reduced);

  useEffect(() => {
    const interval = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(interval);
  }, []);

  useEffect(() => {
    loadDonorProfile();
    loadRequests();
    const interval = setInterval(loadRequests, 5000);
    return () => clearInterval(interval);
  }, []);

  const loadDonorProfile = async () => {
    try {
      const profile = await donor.getMe();
      if (profile.latitude && profile.longitude) {
        setDonorLocation({ lat: profile.latitude, lng: profile.longitude });
      }
    } catch (err) {
      if (import.meta.env.DEV) console.error('Failed to load donor profile', err);
    }
  };

  const loadRequests = async () => {
    if (document.hidden) return;
    try {
      const data = await requests.nearby();
      setReqs(data);

      const newOpen = data.find(
        (r) => r.status === 'OPEN' && r.myStatus === 'NOTIFIED' && !seenAlerts.current.has(r.requestId)
      );
      if (newOpen) {
        seenAlerts.current.add(newOpen.requestId);
        setSelectedReq(newOpen);
        try {
          new Audio(
            'data:audio/wav;base64,UklGRnoGAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQoGAACBhYqFbF1fdJivrJBhNjVgodDbq2EcBj+a2/LDciUFLIHO8tiJNwgZaLvt559NEAxQp+PwtmMcBjiR1/LMeSwFJHfH8N2QQAoUXrTp66hVFApGn+DyvmwhBCx+zPDTgjMGHm6+6+OZSA0PVqzn77BdGAg+mNr0xnMpBSh7yvDahzsIGGS56eeXTA0MUqjm77RfGgg6lNXvyHMqBSV3x/DdjUAKFF6z6+ijVRQKRp/g8r5sIQQsfsz/3YIz='
          ).play();
        } catch {}
      }
    } catch (err) {
      if (import.meta.env.DEV) console.error('Failed to load nearby:', err);
      toast('Failed to load requests', 'error');
    }
  };

  const handleAccept = async () => {
    setAccepting(true);
    try {
      const result = await requests.accept(selectedReq.requestId);
      setAcceptResult(result);

      setLoadingContact(true);
      try {
        const contact = await requests.getContact(selectedReq.requestId);
        setContactData(contact);
      } catch (contactErr) {
        if (import.meta.env.DEV) console.error('Failed to load contact', contactErr);
      } finally {
        setLoadingContact(false);
      }
    } catch (err) {
      if (err.code === 'REQUEST_ALREADY_FILLED') {
        setAcceptResult({ filled: true });
      } else if (err.status === 403) {
        toast('You are not available to accept requests', 'error');
        setSelectedReq(null);
      } else {
        toast('Failed to accept request', 'error');
        setSelectedReq(null);
      }
    } finally {
      setAccepting(false);
    }
  };

  const handleDecline = async () => {
    try {
      await requests.decline(selectedReq.requestId);
      setSelectedReq(null);
      setShowDeclineConfirm(false);
      toast('You declined this request. The hospital will find another donor.', 'info');
      loadRequests();
    } catch {
      toast('Failed to decline', 'error');
    }
  };

  const mapMarkers = useMemo(
    () =>
      reqs
        .filter((r) => r.hospitalLatitude && r.hospitalLongitude)
        .map((r) => {
          const style = getUrgencyStyle(r.urgency);
          const bloodStyle = getBloodStyle(r.bloodGroup);
          return {
            id: r.requestId,
            lat: r.hospitalLatitude,
            lng: r.hospitalLongitude,
            bloodGroup: bloodStyle.label,
            urgency: r.urgency,
            popup: (
              <div className="space-y-2 min-w-[200px]">
                <div className="font-bold text-base">{r.hospitalName}</div>
                <div className="flex items-center gap-2 text-xs">
                  <span className="font-semibold" style={{ color: bloodStyle.fill }}>
                    {bloodStyle.label}
                  </span>
                  <span className="text-white/50">•</span>
                  <span>{r.unitsNeeded} units needed</span>
                </div>
                <div className="flex items-center gap-2 text-xs text-white/60">
                  <span>{formatDistance(r.distanceKm)} away</span>
                  <span>•</span>
                  <span>{timeUntil(r.expiresAt)}</span>
                </div>
                <div className="flex items-center gap-2 text-xs">
                  <span
                    className="font-semibold"
                    style={{
                      color:
                        style.text === 'text-crimson'
                          ? '#FF2D55'
                          : style.text === 'text-gold'
                          ? '#FFB020'
                          : '#14B8A6',
                    }}
                  >
                    {style.label}
                  </span>
                </div>
                {r.hospitalLatitude && r.hospitalLongitude && (
                  <a
                    href={`https://www.google.com/maps/dir/?api=1&destination=${r.hospitalLatitude},${r.hospitalLongitude}`}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-block mt-1 text-xs text-blue-400 hover:text-blue-300 underline"
                  >
                    Open in Google Maps
                  </a>
                )}
              </div>
            ),
          };
        }),
    [reqs]
  );

  const handleCardClick = useCallback((req) => {
    setSelectedReq(req);
    if (req.hospitalLatitude && req.hospitalLongitude) {
      setFlyToId(req.requestId);
      setHighlightedId(req.requestId);
    }
  }, []);

  const handleMarkerClick = useCallback((id) => {
    setHighlightedId(id);
    const el = cardRefs.current[id];
    if (el) el.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }, []);

  const mapCenter = useMemo(() => {
    if (donorLocation) return [donorLocation.lat, donorLocation.lng];
    if (mapMarkers.length > 0) return [mapMarkers[0].lat, mapMarkers[0].lng];
    return [15.5, 80.0];
  }, [donorLocation, mapMarkers]);

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-4xl font-bold">Nearby Requests</h1>
        {reqs.length > 0 && (
          <span className="glass px-3 py-1.5 rounded-full text-xs font-semibold text-white/80">
            {reqs.length} request{reqs.length !== 1 ? 's' : ''}
          </span>
        )}
      </div>

      <div className="glass rounded-3xl overflow-hidden" style={{ height: '420px' }}>
        <Suspense fallback={<div className="skeleton h-full rounded-3xl" />}>
          <MapView
            center={mapCenter}
            zoom={donorLocation ? 12 : 6}
            markers={mapMarkers}
            donorPosition={donorLocation}
            alertRadiusKm={25}
            onMarkerClick={handleMarkerClick}
            selectedMarkerId={highlightedId}
            flyToId={flyToId}
            showLegend={reqs.length > 0}
            emptyMessage="No open requests near you right now."
            style={MAP_CONTAINER_STYLE}
          />
        </Suspense>
      </div>

      {reqs.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center">
          <Heart className="w-16 h-16 mx-auto mb-4 text-white/40" />
          <h3 className="text-2xl font-bold mb-2">No requests nearby</h3>
          <p className="text-white/60">
            All nearby requests have been filled or there are no urgent needs at the moment.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4">
          {reqs.map((req, idx) => {
            const style = getUrgencyStyle(req.urgency);
            const itemVars = getListItemVariants(idx, reduced);
            const isSelected = highlightedId === req.requestId;
            return (
              <motion.div
                key={req.requestId}
                ref={(el) => {
                  cardRefs.current[req.requestId] = el;
                }}
                initial={itemVars.initial}
                animate={itemVars.animate}
                whileHover={reduced ? undefined : { y: -2 }}
                className={`glass p-6 rounded-3xl cursor-pointer hover:bg-white/10 transition-colors border ${style.border} ${
                  isSelected ? 'ring-2 ring-gold/70 shadow-lg shadow-gold/10' : ''
                }`}
                onClick={() => handleCardClick(req)}
              >
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-4">
                    <div
                      className={`w-16 h-16 rounded-full ${style.gradientSubtle} flex items-center justify-center font-bold text-xl`}
                    >
                      {bloodGroupDisplay(req.bloodGroup)}
                    </div>
                    <div>
                      <h3 className="font-bold text-lg">{req.hospitalName}</h3>
                      <p className="text-sm text-white/60">
                        {req.hospitalCity} • {formatDistance(req.distanceKm)}
                      </p>
                      <p className="text-sm text-white/80">
                        {req.unitsAccepted}/{req.unitsNeeded} units accepted
                      </p>
                      {req.matchType && (
                        <p className="text-xs text-white/60 mt-1">
                          {req.matchType === 'EXACT' ? 'Exact blood group match' : 'Compatible blood group'}
                        </p>
                      )}
                    </div>
                  </div>
                  <div className="text-right">
                    <div className="inline-flex items-center gap-1.5 justify-end">
                      {req.urgency === 'CRITICAL' && <EcgPulseBadge />}
                      <span className={`${style.text} font-bold text-sm uppercase`}>{req.urgency}</span>
                    </div>
                    <p className="text-sm text-white/60 mt-1">{timeUntil(req.expiresAt)}</p>
                    {req.myStatus === 'ACCEPTED' && (
                      <p className="text-xs text-teal mt-1 font-semibold">Accepted</p>
                    )}
                    {req.myStatus === 'NOTIFIED' && !req.actionable && req.blockedReason && (
                      <p className="text-xs text-gold mt-1">
                        {req.blockedReason === 'DONOR_BUSY'
                          ? 'Commitment active'
                          : req.blockedReason === 'DONOR_IN_COOLDOWN'
                          ? 'In cooldown'
                          : req.blockedReason === 'FILLED'
                          ? 'Filled'
                          : req.blockedReason === 'EXPIRED'
                          ? 'Expired'
                          : ''}
                      </p>
                    )}
                  </div>
                </div>
              </motion.div>
            );
          })}
        </div>
      )}

      {/* Accept modal: critical CTA buttons render IMMEDIATELY with zero entrance animation or click delay */}
      <AnimatePresence>
        {selectedReq && !acceptResult && !showDeclineConfirm && (
          <motion.div
            initial={backdropVariants.initial}
            animate={backdropVariants.animate}
            exit={backdropVariants.exit}
            className="fixed inset-0 bg-black/80 backdrop-blur-md flex items-center justify-center z-50 p-4"
            onClick={() => !accepting && setSelectedReq(null)}
          >
            <div
              className="glass p-8 rounded-4xl max-w-md w-full glow-crimson relative border border-white/15"
              onClick={(e) => e.stopPropagation()}
            >
              <button
                onClick={() => setSelectedReq(null)}
                className="absolute top-4 right-4 text-white/60 hover:text-white"
                aria-label="Close alert"
              >
                <X />
              </button>
              {(() => {
                const reqStyle = getUrgencyStyle(selectedReq.urgency);
                return (
                  <div
                    className={`w-24 h-24 mx-auto mb-6 rounded-full ${reqStyle.gradientSubtle} flex items-center justify-center font-bold text-3xl`}
                  >
                    {bloodGroupDisplay(selectedReq.bloodGroup)}
                  </div>
                );
              })()}
              <h3 className="text-2xl font-bold text-center mb-1">{selectedReq.hospitalName}</h3>
              <p className="text-center text-white/80 font-medium mb-6">
                {formatDistance(selectedReq.distanceKm)} away
              </p>
              <div className="space-y-4 mb-6">
                <div className="flex justify-between text-sm">
                  <span className="text-white/60">Units needed</span>
                  <span className="font-bold">{selectedReq.unitsNeeded}</span>
                </div>
                <div className="flex justify-between text-sm">
                  <span className="text-white/60">Urgency</span>
                  <span className={`font-bold inline-flex items-center gap-1.5 ${getUrgencyStyle(selectedReq.urgency).text}`}>
                    {selectedReq.urgency === 'CRITICAL' && <EcgPulseBadge />}
                    {selectedReq.urgency}
                  </span>
                </div>
                <div className="flex justify-between text-sm">
                  <span className="text-white/60">Expires in</span>
                  <span className="font-bold">{timeUntil(selectedReq.expiresAt)}</span>
                </div>
              </div>
              <div className="space-y-3">
                <button
                  onClick={handleAccept}
                  disabled={accepting || (selectedReq.myStatus === 'NOTIFIED' && !selectedReq.actionable)}
                  className="btn-primary w-full text-lg py-4 disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  {accepting
                    ? 'Accepting...'
                    : selectedReq.myStatus === 'NOTIFIED' && !selectedReq.actionable
                    ? selectedReq.blockedReason === 'DONOR_BUSY'
                      ? 'You have an active commitment'
                      : selectedReq.blockedReason === 'DONOR_IN_COOLDOWN'
                      ? 'You are in cooldown period'
                      : selectedReq.blockedReason === 'FILLED'
                      ? 'Request filled'
                      : selectedReq.blockedReason === 'EXPIRED'
                      ? 'Request expired'
                      : 'Cannot accept'
                    : 'Accept'}
                </button>
                {selectedReq.myStatus === 'NOTIFIED' && selectedReq.actionable && (
                  <button
                    onClick={() => setShowDeclineConfirm(true)}
                    disabled={accepting}
                    className="btn-secondary w-full"
                  >
                    Decline
                  </button>
                )}
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Decline confirm modal */}
      <AnimatePresence>
        {showDeclineConfirm && selectedReq && (
          <motion.div
            initial={backdropVariants.initial}
            animate={backdropVariants.animate}
            exit={backdropVariants.exit}
            className="fixed inset-0 bg-black/80 backdrop-blur-md flex items-center justify-center z-50 p-4"
          >
            <motion.div
              initial={liftVariants.initial}
              animate={liftVariants.animate}
              exit={liftVariants.exit}
              className="glass p-8 rounded-4xl max-w-md w-full border border-white/15"
            >
              <AlertTriangle className="w-16 h-16 mx-auto mb-4 text-gold" />
              <h3 className="text-2xl font-bold text-center mb-4">Decline this request?</h3>
              <p className="text-white/80 text-center mb-6">
                A patient needs {selectedReq.unitsNeeded} unit(s) of {bloodGroupDisplay(selectedReq.bloodGroup)} blood (
                {selectedReq.urgency}). You cannot undo this and the hospital will look for another donor.
              </p>
              <div className="space-y-3">
                <button onClick={() => setShowDeclineConfirm(false)} className="btn-primary w-full">
                  Go back
                </button>
                <button onClick={handleDecline} className="btn-secondary w-full">
                  Yes, decline
                </button>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Accepted result modal (feedback plays AFTER Accept action) */}
      <AnimatePresence>
        {acceptResult && (
          <motion.div
            initial={backdropVariants.initial}
            animate={backdropVariants.animate}
            exit={backdropVariants.exit}
            className="fixed inset-0 bg-black/90 backdrop-blur-md flex items-center justify-center z-50 p-4 overflow-y-auto"
          >
            <motion.div
              initial={liftVariants.initial}
              animate={liftVariants.animate}
              exit={liftVariants.exit}
              className="glass p-8 rounded-4xl max-w-2xl w-full my-8 border border-white/15"
            >
              {acceptResult.filled ? (
                <div className="text-center">
                  <div className="w-24 h-24 mx-auto mb-6 rounded-full bg-teal/20 flex items-center justify-center">
                    <Heart className="w-12 h-12 text-teal" />
                  </div>
                  <h3 className="text-2xl font-bold mb-4">This request has just been filled</h3>
                  <p className="text-white/60 mb-6">
                    Thank you for responding. You will be alerted for the next one.
                  </p>
                  <button
                    onClick={() => {
                      setSelectedReq(null);
                      setAcceptResult(null);
                      loadRequests();
                    }}
                    className="btn-primary"
                  >
                    Back to alerts
                  </button>
                </div>
              ) : loadingContact ? (
                <div className="text-center py-12">
                  <div className="animate-spin w-12 h-12 border-4 border-gold border-t-transparent rounded-full mx-auto mb-4" />
                  <p className="text-white/60">Loading hospital details...</p>
                </div>
              ) : contactData ? (
                <AcceptedRequestView
                  contact={contactData}
                  result={acceptResult}
                  onClose={() => {
                    setSelectedReq(null);
                    setAcceptResult(null);
                    setContactData(null);
                    loadRequests();
                  }}
                  now={now}
                />
              ) : (
                <div className="text-center">
                  <AlertTriangle className="w-16 h-16 mx-auto mb-4 text-gold" />
                  <h3 className="text-xl font-bold mb-4">Accepted, but couldn't load hospital details</h3>
                  <p className="text-white/60 mb-6">
                    You are #{acceptResult.position} of {acceptResult.of} donors. Please check My Responses for full
                    details.
                  </p>
                  <button
                    onClick={() => {
                      setSelectedReq(null);
                      setAcceptResult(null);
                      loadRequests();
                    }}
                    className="btn-primary"
                  >
                    Continue
                  </button>
                </div>
              )}
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
};

const AcceptedRequestView = ({ contact, result, onClose, now }) => {
  const deadlineInfo = (() => {
    if (!contact.reachDeadline) {
      return { hasWindow: false, deadline: new Date(contact.expiresAt), expired: false };
    }
    const deadline = new Date(contact.reachDeadline);
    const expired = deadline.getTime() < now;
    return { hasWindow: true, deadline, expired };
  })();

  const countdown = (() => {
    if (deadlineInfo.expired) return null;
    const remaining = deadlineInfo.deadline.getTime() - now;
    if (remaining <= 0) return null;
    const minutes = Math.floor(remaining / 60000);
    const seconds = Math.floor((remaining % 60000) / 1000);
    return `${minutes}:${seconds.toString().padStart(2, '0')}`;
  })();

  const criticalityMessage = {
    CRITICAL: `A patient urgently needs ${contact.unitsNeeded} unit(s) of ${bloodGroupDisplay(
      contact.bloodGroup
    )} blood. Every minute matters.`,
    URGENT: `A patient needs ${contact.unitsNeeded} unit(s) of ${bloodGroupDisplay(contact.bloodGroup)} blood soon.`,
    ROUTINE: `A planned transfusion needs ${contact.unitsNeeded} unit(s) of ${bloodGroupDisplay(
      contact.bloodGroup
    )} blood.`,
  };

  return (
    <div className="space-y-6">
      <SuccessMoment
        title={`Please go to ${contact.hospitalName} now`}
        subtitle={`You are #${result.position} of ${result.of} donors`}
      />

      <div
        className={`p-4 rounded-2xl border-2 ${
          contact.urgency === 'CRITICAL'
            ? 'bg-crimson/10 border-crimson/30'
            : contact.urgency === 'URGENT'
            ? 'bg-gold/10 border-gold/30'
            : 'bg-teal/10 border-teal/30'
        }`}
      >
        <p
          className={`font-semibold ${
            contact.urgency === 'CRITICAL'
              ? 'text-crimson'
              : contact.urgency === 'URGENT'
              ? 'text-gold'
              : 'text-teal'
          }`}
        >
          {criticalityMessage[contact.urgency]}
        </p>
      </div>

      {deadlineInfo.expired ? (
        <div className="p-4 rounded-2xl bg-gold/10 border border-gold/30">
          <p className="text-gold font-semibold">
            Your time window has passed. Please call the hospital now to confirm they still need you.
          </p>
        </div>
      ) : countdown ? (
        <div className="p-4 rounded-2xl bg-teal/10 border border-teal/30">
          <div className="flex items-center justify-between">
            <span className="text-white/80">Please reach within</span>
            <span className="text-2xl font-bold font-mono text-teal">{countdown}</span>
          </div>
          <p className="text-xs text-white/60 mt-2">Deadline: {deadlineInfo.deadline.toLocaleTimeString()}</p>
        </div>
      ) : (
        <div className="p-4 rounded-2xl bg-gold/10 border border-gold/30">
          <p className="text-white/80">Please go as soon as possible</p>
          <p className="text-sm text-white/60 mt-1">Request closes at {new Date(contact.expiresAt).toLocaleTimeString()}</p>
        </div>
      )}

      <div className="glass p-6 rounded-3xl space-y-4">
        <h3 className="text-xl font-bold mb-4">{contact.hospitalName}</h3>
        <p className="text-white/80">{contact.address}</p>
        <p className="text-white/60">{contact.city}</p>
        <div className="flex gap-3 mt-4">
          <a
            href={`https://www.google.com/maps/dir/?api=1&destination=${contact.latitude},${contact.longitude}`}
            target="_blank"
            rel="noopener noreferrer"
            className="btn-primary flex-1 flex items-center justify-center gap-2"
          >
            <Navigation className="w-5 h-5" />
            Get directions
          </a>
          <a href={`tel:${contact.phone}`} className="btn-secondary flex-1 flex items-center justify-center gap-2">
            <Phone className="w-5 h-5" />
            Call hospital
          </a>
        </div>
      </div>

      <div className="glass p-6 rounded-3xl">
        <h3 className="text-lg font-bold mb-4">What happens next</h3>
        <ol className="space-y-3 list-decimal list-inside">
          <li className="text-white/80">Go to the hospital now and avoid delays</li>
          <li className="text-white/80">
            Carry a government photo ID such as Aadhaar and tell the reception you are a GoldenHour donor for this
            request
          </li>
          <li className="text-white/80">
            The hospital staff will explain the whole process and check your health first, and the medical officer
            decides on the day
          </li>
          <li className="text-white/80">If you cannot reach in time, call the hospital immediately</li>
        </ol>
        <p className="text-sm text-white/60 mt-4 p-3 rounded-2xl bg-gold/10">
          Do not travel if you feel unwell. Have water and a light meal before donating.
        </p>
      </div>

      <button onClick={onClose} className="btn-secondary w-full">
        Back to dashboard
      </button>
    </div>
  );
};
