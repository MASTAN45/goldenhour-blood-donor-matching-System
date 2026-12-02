/**
 * Hospital Location Step - search address, pick result, drag pin, confirm.
 */

import { MapPin, CheckCircle, AlertCircle } from 'lucide-react';

export const HospitalLocationStep = ({
  formData,
  onChange,
  errors,
  focusField
}) => {
  const hasLocation = formData.latitude && formData.longitude;

  return (
    <div className="space-y-4">
      <h3 className="text-xl font-bold">Set Hospital Location</h3>
      
      <div className="glass p-4 rounded-2xl border border-gold/30">
        <div className="flex items-start gap-3">
          <AlertCircle className="w-5 h-5 text-gold flex-shrink-0 mt-0.5" />
          <div className="text-sm">
            <p className="font-medium text-gold mb-1">Location verification</p>
            <p className="text-white/80">
              The admin will compare the pin you place with your registered address to verify
              your hospital location. Do not rely on "current location" — staff may register
              from home.
            </p>
          </div>
        </div>
      </div>

      {!hasLocation ? (
        <div className="glass p-6 rounded-2xl text-center">
          <MapPin className="w-12 h-12 text-gold mx-auto mb-4" />
          <p className="text-white/80 mb-2">
            Place a pin on the map to mark your hospital location
          </p>
          <p className="text-xs text-white/60 mb-4">
            You can search your address, select from results, then drag the pin to the exact location
          </p>
          <button
            type="button"
            onClick={() => {
              const event = new CustomEvent('openLocationPicker');
              window.dispatchEvent(event);
            }}
            className="btn-primary"
            autoFocus={focusField === 'latitude'}
          >
            Open Map & Select Location
          </button>
        </div>
      ) : (
        <div className="glass p-6 rounded-2xl">
          <div className="flex items-start gap-3 mb-4">
            <CheckCircle className="w-6 h-6 text-green-500 flex-shrink-0" />
            <div className="flex-1">
              <p className="font-medium text-green-500 mb-1">Location confirmed</p>
              <p className="text-xs text-white/60">
                Coordinates: {formData.latitude.toFixed(6)}, {formData.longitude.toFixed(6)}
              </p>
              <p className="text-xs text-white/60 mt-1">
                Address: {formData.address}, {formData.city}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => {
              const event = new CustomEvent('openLocationPicker');
              window.dispatchEvent(event);
            }}
            className="btn-secondary w-full"
          >
            Change Location
          </button>
        </div>
      )}

      {errors.location && (
        <div className="flex items-start gap-2 text-xs text-crimson">
          <AlertCircle className="w-4 h-4 flex-shrink-0 mt-0.5" />
          <span>{errors.location}</span>
        </div>
      )}

      <div className="text-xs text-white/60 space-y-1">
        <p className="font-medium">How to set your location:</p>
        <ol className="list-decimal list-inside space-y-1 ml-2">
          <li>Search for your hospital address in the map</li>
          <li>Select the correct result from the list</li>
          <li>Drag the pin to mark the exact hospital entrance</li>
          <li>Confirm the location</li>
        </ol>
      </div>
    </div>
  );
};
