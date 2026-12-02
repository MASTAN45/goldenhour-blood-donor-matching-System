import { useState } from 'react';
import { X } from 'lucide-react';
import { LocationPicker } from '../LocationPicker';
import { donor } from '../../lib/api';

export const EligibilityFixModal = ({ type, onClose, onSuccess }) => {
  const [date, setDate] = useState('');
  const [accepted, setAccepted] = useState(false);
  const [loading, setLoading] = useState(false);

  const handleLocationFix = async (lat, lng) => {
    setLoading(true);
    try {
      await donor.updateLocation(lat, lng);
      onSuccess();
    } catch (err) {
      alert('Failed to update location');
    } finally {
      setLoading(false);
    }
  };

  const handleAvailabilityFix = async () => {
    setLoading(true);
    try {
      await donor.updateAvailability(true);
      onSuccess();
    } catch (err) {
      alert('Failed to update availability');
    } finally {
      setLoading(false);
    }
  };

  const handleHealthFix = async () => {
    if (!accepted) return;
    setLoading(true);
    try {
      await donor.updateHealthDeclaration(true);
      onSuccess();
    } catch (err) {
      alert('Failed to update health declaration');
    } finally {
      setLoading(false);
    }
  };

  const handleDateFix = async () => {
    if (!date) return;
    setLoading(true);
    try {
      await donor.updateLastDonation(date);
      onSuccess();
    } catch (err) {
      alert('Failed to update last donation date');
    } finally {
      setLoading(false);
    }
  };

  if (type === 'location') {
    return (
      <div className="fixed inset-0 bg-black/80 flex items-center justify-center p-4 z-50">
        <LocationPicker
          onSelect={handleLocationFix}
          onCancel={onClose}
        />
      </div>
    );
  }

  return (
    <div className="fixed inset-0 bg-black/80 flex items-center justify-center p-4 z-50">
      <div className="glass p-6 rounded-3xl max-w-md w-full">
        <div className="flex items-center justify-between mb-6">
          <h3 className="text-xl font-bold">
            {type === 'availability' && 'Turn On Availability'}
            {type === 'health' && 'Health Declaration'}
            {type === 'lastDonation' && 'Last Donation Date'}
          </h3>
          <button onClick={onClose} className="text-white/60 hover:text-white">
            <X className="w-6 h-6" />
          </button>
        </div>

        {type === 'availability' && (
          <>
            <p className="text-white/60 mb-6">Turn on your availability to receive blood requests.</p>
            <button onClick={handleAvailabilityFix} disabled={loading} className="btn-primary w-full">
              {loading ? 'Updating...' : 'Turn On'}
            </button>
          </>
        )}

        {type === 'health' && (
          <>
            <label className="flex items-start gap-3 glass p-4 rounded-2xl cursor-pointer mb-6">
              <input
                type="checkbox"
                checked={accepted}
                onChange={(e) => setAccepted(e.target.checked)}
                className="w-5 h-5 mt-1"
              />
              <span className="text-sm text-white/80">
                I confirm I am in good health and eligible to donate blood.
              </span>
            </label>
            <button onClick={handleHealthFix} disabled={!accepted || loading} className="btn-primary w-full">
              {loading ? 'Updating...' : 'Confirm'}
            </button>
          </>
        )}

        {type === 'lastDonation' && (
          <>
            <input
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
              max={new Date().toISOString().split('T')[0]}
              className="w-full glass px-4 py-3 rounded-2xl mb-6"
            />
            <button onClick={handleDateFix} disabled={!date || loading} className="btn-primary w-full">
              {loading ? 'Updating...' : 'Save Date'}
            </button>
          </>
        )}
      </div>
    </div>
  );
};