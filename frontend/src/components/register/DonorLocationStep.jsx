/**
 * Donor Location Step - can be skipped.
 * Implements PROMPT 3 A0 requirements.
 */

import { MapPin, AlertCircle, CheckCircle } from 'lucide-react';

export const DonorLocationStep = ({
  formData,
  onChange,
  errors,
  focusField
}) => {
  const hasLocation = formData.latitude && formData.longitude;

  return (
    <div className="space-y-4">
      <h3 className="text-xl font-bold">Share Your Location</h3>
      
      <p className="text-white/80 text-sm">
        Sharing your location helps us send you alerts for urgent blood requests near you.
        You can also skip this step and add it later from your profile.
      </p>

      {!hasLocation ? (
        <div className="glass p-6 rounded-2xl text-center">
          <MapPin className="w-12 h-12 text-gold mx-auto mb-4" />
          <p className="text-white/80 mb-4">
            Click the button below to select your location on a map
          </p>
          <button
            type="button"
            onClick={() => {
              // This will be handled by parent component
              const event = new CustomEvent('openLocationPicker');
              window.dispatchEvent(event);
            }}
            className="btn-primary"
            autoFocus={focusField === 'latitude'}
          >
            Choose Location on Map
          </button>
        </div>
      ) : (
        <div className="glass p-6 rounded-2xl">
          <div className="flex items-start gap-3 mb-4">
            <CheckCircle className="w-6 h-6 text-green-500 flex-shrink-0" />
            <div className="flex-1">
              <p className="font-medium text-green-500 mb-1">Location set</p>
              <p className="text-xs text-white/60">
                Coordinates: {formData.latitude.toFixed(4)}, {formData.longitude.toFixed(4)}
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

      <div className="glass p-4 rounded-2xl border border-gold/30">
        <div className="flex items-start gap-3">
          <AlertCircle className="w-5 h-5 text-gold flex-shrink-0 mt-0.5" />
          <div className="text-sm">
            <p className="font-medium text-gold mb-1">Skip for now</p>
            <p className="text-white/80">
              If you skip this step, you will not receive urgent blood request alerts until
              you share your location. You can add it anytime from your donor profile.
            </p>
          </div>
        </div>
      </div>

      <div className="p-4 rounded-xl bg-white/5 border border-white/10 space-y-3">
        <div className="text-xs text-white/75 space-y-1">
          <p className="font-semibold text-white">
            Privacy Policy &amp; Health/Location Data Consent (Version 2026-11-v1)
          </p>
          <p>
            By registering, you consent to GoldenHour processing your contact details, blood group,
            health declaration status, and approximate emergency matching distance to connect you
            with verified hospitals. Your exact address is never shared with hospitals, and you can
            export or delete your account at any time.
          </p>
        </div>

        <label
          htmlFor="privacyConsentAccepted"
          className="flex items-start gap-3 cursor-pointer text-sm text-white/90"
        >
          <input
            id="privacyConsentAccepted"
            name="privacyConsentAccepted"
            type="checkbox"
            checked={Boolean(formData.privacyConsentAccepted)}
            onChange={(e) => onChange('privacyConsentAccepted', e.target.checked)}
            className="mt-0.5 w-4 h-4 rounded border-white/30 bg-white/10 text-crimson focus:ring-crimson"
          />
          <span>
            I have read and agree to the{' '}
            <a href="/privacy" target="_blank" rel="noopener noreferrer" className="text-gold underline">
              Privacy Policy (v2026-11-v1)
            </a>{' '}
            and consent to health eligibility &amp; emergency location matching.
            <span className="text-crimson ml-1" aria-label="required">*</span>
          </span>
        </label>

        {errors?.privacyConsentAccepted && (
          <p className="text-xs text-crimson" role="alert">
            {errors.privacyConsentAccepted}
          </p>
        )}
      </div>
    </div>
  );
};
