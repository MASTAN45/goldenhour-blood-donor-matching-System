import { motion } from 'framer-motion';
import { Check } from 'lucide-react';

export const LocationStep = ({ formData, onLocationClick }) => {
  return (
    <motion.div initial={{ opacity: 0, x: 20 }} animate={{ opacity: 1, x: 0 }} className="space-y-4">
      <h2 className="text-2xl font-bold mb-6">Location (Optional)</h2>

      <p className="text-white/60 mb-6">
        Share your location to receive nearby blood requests. You can skip this and add it later.
      </p>

      {formData.latitude && formData.longitude && (
        <div className="glass p-4 rounded-2xl flex items-start gap-3">
          <Check className="w-5 h-5 text-teal flex-shrink-0 mt-0.5" />
          <div className="flex-1">
            <div className="font-semibold">Location saved</div>
            <div className="text-sm text-white/60 font-mono">
              {formData.latitude.toFixed(4)}, {formData.longitude.toFixed(4)}
            </div>
          </div>
        </div>
      )}

      <button onClick={onLocationClick} className="btn-secondary w-full">
        {formData.latitude ? 'Change Location' : 'Choose Location'}
      </button>
    </motion.div>
  );
};