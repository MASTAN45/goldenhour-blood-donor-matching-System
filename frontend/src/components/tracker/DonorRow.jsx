import { Phone, User, Check, X } from 'lucide-react';
import { useState } from 'react';
import { motion } from 'framer-motion';
import { bloodGroupDisplay } from '../../lib/utils';
import { requests } from '../../lib/api';
import { useToast } from '../Toast';
import { getListItemVariants, useReducedMotionSafe } from '../../motion';

export const DonorRow = ({ response, index, requestId, onUpdate }) => {
  const [processing, setProcessing] = useState(false);
  const toast = useToast();
  const reduced = useReducedMotionSafe();
  const isAccepted = response.status === 'ACCEPTED';
  const isConfirmed = response.status === 'CONFIRMED_DONATED';
  const itemVars = getListItemVariants(index || 0, reduced);

  const handleConfirm = async () => {
    setProcessing(true);
    try {
      await requests.confirmDonation(requestId, response.responseId);
      toast('Donation confirmed', 'success');
      if (onUpdate) onUpdate();
    } catch {
      toast('Failed to confirm donation', 'error');
    } finally {
      setProcessing(false);
    }
  };

  const handleNoShow = async () => {
    setProcessing(true);
    try {
      await requests.markNoShow(requestId, response.responseId);
      toast('Marked as no-show', 'info');
      if (onUpdate) onUpdate();
    } catch {
      toast('Failed to mark no-show', 'error');
    } finally {
      setProcessing(false);
    }
  };

  return (
    <motion.div
      initial={itemVars.initial}
      animate={itemVars.animate}
      className="glass p-4 rounded-2xl flex items-center justify-between"
    >
      <div className="flex items-center gap-3">
        <div className={`w-10 h-10 rounded-full flex items-center justify-center ${
          isConfirmed ? 'bg-teal/20' :
          isAccepted ? 'bg-gold/20' : 
          'bg-white/10'
        }`}>
          <User className={`w-5 h-5 ${
            isConfirmed ? 'text-teal' :
            isAccepted ? 'text-gold' : 
            'text-white/60'
          }`} />
        </div>
        <div>
          <p className="font-semibold">
            {isAccepted || isConfirmed ? response.donorName : response.donorLabel}
          </p>
          <p className="text-sm text-white/60">
            {bloodGroupDisplay(response.bloodGroup)} • {response.distanceKm.toFixed(1)} km
          </p>
        </div>
      </div>
      <div className="flex items-center gap-3">
        <span className={`px-3 py-1 rounded-full text-xs font-semibold ${
          isConfirmed ? 'bg-teal/20 text-teal' :
          isAccepted ? 'bg-gold/20 text-gold' :
          response.status === 'DECLINED' ? 'bg-white/10 text-white/60' :
          response.status === 'NO_SHOW' ? 'bg-crimson/20 text-crimson' :
          response.status === 'WITHDRAWN' ? 'bg-white/10 text-white/60' :
          'bg-gold/20 text-gold'
        }`}>
          {response.status}
        </span>
        {isAccepted && response.donorPhone && (
          <>
            <a href={`tel:${response.donorPhone}`} className="btn-secondary p-2">
              <Phone className="w-4 h-4" />
            </a>
            <button 
              onClick={handleConfirm}
              disabled={processing}
              className="btn-primary p-2 bg-teal disabled:opacity-50"
              title="Confirm donation"
            >
              <Check className="w-4 h-4" />
            </button>
            <button 
              onClick={handleNoShow}
              disabled={processing}
              className="btn-secondary p-2 bg-crimson/20 hover:bg-crimson/30 disabled:opacity-50"
              title="Mark as no-show"
            >
              <X className="w-4 h-4" />
            </button>
          </>
        )}
      </div>
    </motion.div>
  );
};