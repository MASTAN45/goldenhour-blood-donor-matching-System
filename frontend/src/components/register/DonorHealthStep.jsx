/**
 * Donor Health Step with explicit declarations.
 * PROMPT 3.1 PART 3: Last donation as radio group with IST date handling
 * PART A FIX: Use batch updates to prevent state race conditions
 */

import { AlertCircle, CheckCircle } from 'lucide-react';

/**
 * Get today's date in YYYY-MM-DD format in IST timezone
 * NEVER use toISOString() - between 00:00-05:30 IST it returns yesterday
 */
function todayIST() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(new Date());
}

/**
 * Add days to a date string (YYYY-MM-DD)
 */
function addDays(dateStr, days) {
  const date = new Date(dateStr + 'T00:00:00');
  date.setDate(date.getDate() + days);
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(date);
}

/**
 * Format date for display (e.g., "15 Dec 2026")
 */
function formatDate(dateStr) {
  const date = new Date(dateStr + 'T00:00:00');
  return new Intl.DateTimeFormat('en-IN', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    timeZone: 'Asia/Kolkata'
  }).format(date);
}

export const DonorHealthStep = ({
  formData,
  onChange,
  onBlur,
  errors,
  touched,
  focusField
}) => {
  const handleHealthDeclaration = (value) => {
    onChange('healthDeclarationOk', value);
    onBlur('healthDeclarationOk');
  };

  // Radio state for last donation
  const donationStatus = formData.lastDonationDate ? 'donated' : (formData.neverDonated ? 'never' : null);

  const handleDonationStatusChange = (status) => {
    if (status === 'never') {
      onChange('neverDonated', true);
      onChange('lastDonationDate', '');
      onChange({ neverDonated: true, lastDonationDate: '' });
    } else if (status === 'donated') {
      onChange('neverDonated', false);
      onChange({ neverDonated: false });
      // Keep existing date if any
    }
  };

  const handleDateChange = (e) => {
    const value = e.target.value;
    // Batch update
    onChange({ lastDonationDate: value, neverDonated: false });
  };

  const handleDateBlur = () => {
    onBlur('lastDonationDate');
  };

  // Calculate next donation date if date is valid
  let nextDonationDate = null;
  let nextDonationPreview = null;
  if (formData.lastDonationDate && !errors.lastDonationDate) {
    const cooldownDays = formData.gender === 'MALE' ? 90 : 120;
    nextDonationDate = addDays(formData.lastDonationDate, cooldownDays);
    nextDonationPreview = formatDate(nextDonationDate);
  }

  // Calculate minimum date (DOB + 18 years) for date field
  let minDate = '';
  if (formData.dateOfBirth) {
    const dob = new Date(formData.dateOfBirth + 'T00:00:00');
    dob.setFullYear(dob.getFullYear() + 18);
    minDate = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(dob);
  }

  const maxDate = todayIST();

  return (
    <div className="space-y-6">
      {/* Health Declaration */}
      <div>
        <label className="block text-sm mb-3">
          Health Declaration
          <span className="text-crimson ml-1" aria-label="required">*</span>
        </label>

        <div className="space-y-3 mb-3">
          <div className="glass p-4 rounded-2xl text-sm text-white/80 space-y-2">
            <p className="font-medium">To donate blood safely, you must confirm that:</p>
            <ul className="list-disc list-inside space-y-1 text-xs">
              <li>You are in good health today</li>
              <li>You have not had any surgery in the last 6 months</li>
              <li>You are not taking antibiotics or other medications that prevent donation</li>
              <li>You do not have any infectious diseases (HIV, Hepatitis, etc.)</li>
              <li>You understand that donation is only possible after the waiting period since your last donation</li>
            </ul>
          </div>
        </div>

        <div className="space-y-2">
          <button
            type="button"
            onClick={() => handleHealthDeclaration(true)}
            className={`w-full p-4 rounded-2xl text-left transition-all ${
              formData.healthDeclarationOk === true
                ? 'bg-green-500/20 border-2 border-green-500'
                : 'glass hover:bg-white/10'
            }`}
            autoFocus={focusField === 'healthDeclarationOk'}
          >
            <div className="flex items-start gap-3">
              <CheckCircle className={`w-5 h-5 flex-shrink-0 mt-0.5 ${
                formData.healthDeclarationOk === true ? 'text-green-500' : 'text-white/40'
              }`} />
              <div>
                <p className="font-medium">Yes, I confirm</p>
                <p className="text-xs text-white/60 mt-1">
                  I meet all the health requirements and am eligible to donate blood
                </p>
              </div>
            </div>
          </button>

          <button
            type="button"
            onClick={() => handleHealthDeclaration(false)}
            className={`w-full p-4 rounded-2xl text-left transition-all ${
              formData.healthDeclarationOk === false
                ? 'bg-gold/20 border-2 border-gold'
                : 'glass hover:bg-white/10'
            }`}
          >
            <div className="flex items-start gap-3">
              <AlertCircle className={`w-5 h-5 flex-shrink-0 mt-0.5 ${
                formData.healthDeclarationOk === false ? 'text-gold' : 'text-white/40'
              }`} />
              <div>
                <p className="font-medium">No, not now</p>
                <p className="text-xs text-white/60 mt-1">
                  I cannot confirm this at the moment. You can complete registration but will not receive alerts until eligible.
                </p>
              </div>
            </div>
          </button>
        </div>

        {touched.healthDeclarationOk && errors.healthDeclarationOk && (
          <p className="text-xs text-crimson mt-2 flex items-center gap-2">
            <AlertCircle className="w-4 h-4" />
            {errors.healthDeclarationOk}
          </p>
        )}
      </div>

      {/* Last Donation */}
      <div>
        <fieldset>
          <legend className="block text-sm mb-3">
            Last Donation
            <span className="text-crimson ml-1" aria-label="required">*</span>
          </legend>

          <div className="space-y-3">
            {/* Radio: Never donated */}
            <label
              className={`
                block p-4 rounded-2xl cursor-pointer transition-all
                ${donationStatus === 'never'
                  ? 'bg-gold/20 border-2 border-gold'
                  : 'glass hover:bg-white/10 border-2 border-transparent'
                }
                focus-within:ring-2 focus-within:ring-gold/50 focus-within:ring-offset-2
                focus-within:ring-offset-background
              `}
            >
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <input
                    type="radio"
                    name="donationStatus"
                    value="never"
                    checked={donationStatus === 'never'}
                    onChange={() => handleDonationStatusChange('never')}
                    className="sr-only"
                    required
                    aria-required="true"
                    autoFocus={focusField === 'lastDonationDate' && !donationStatus}
                  />
                  <span className="font-medium">I have never donated</span>
                </div>
                {donationStatus === 'never' && (
                  <CheckCircle className="w-5 h-5 text-gold" />
                )}
              </div>
            </label>

            {/* Radio: Have donated before */}
            <label
              className={`
                block p-4 rounded-2xl cursor-pointer transition-all
                ${donationStatus === 'donated'
                  ? 'bg-gold/20 border-2 border-gold'
                  : 'glass hover:bg-white/10 border-2 border-transparent'
                }
                focus-within:ring-2 focus-within:ring-gold/50 focus-within:ring-offset-2
                focus-within:ring-offset-background
              `}
            >
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <input
                    type="radio"
                    name="donationStatus"
                    value="donated"
                    checked={donationStatus === 'donated'}
                    onChange={() => handleDonationStatusChange('donated')}
                    className="sr-only"
                    required
                    aria-required="true"
                  />
                  <span className="font-medium">I have donated before</span>
                </div>
                {donationStatus === 'donated' && (
                  <CheckCircle className="w-5 h-5 text-gold" />
                )}
              </div>
            </label>

            {/* Date field - only visible if "donated" is selected */}
            {donationStatus === 'donated' && (
              <div className="glass p-4 rounded-2xl">
                <label htmlFor="lastDonationDate" className="block text-sm mb-2">
                  Enter the date of your last donation
                </label>
                <input
                  id="lastDonationDate"
                  name="lastDonationDate"
                  type="date"
                  value={formData.lastDonationDate || ''}
                  onChange={handleDateChange}
                  onBlur={handleDateBlur}
                  min={minDate}
                  max={maxDate}
                  className={`w-full glass px-4 py-3 rounded-2xl [color-scheme:light] dark:[color-scheme:dark] ${
                    touched.lastDonationDate && errors.lastDonationDate ? 'border border-crimson/50' : ''
                  }`}
                  required
                  aria-required="true"
                  aria-invalid={touched.lastDonationDate && errors.lastDonationDate}
                  autoFocus={focusField === 'lastDonationDate' && donationStatus === 'donated'}
                />
                {touched.lastDonationDate && errors.lastDonationDate && (
                  <p className="text-xs text-crimson mt-2 flex items-center gap-2">
                    <AlertCircle className="w-4 h-4" />
                    {errors.lastDonationDate}
                  </p>
                )}
                {nextDonationPreview && (
                  <p className="text-xs text-green-500 mt-2 flex items-center gap-2">
                    <CheckCircle className="w-4 h-4" />
                    You can donate again from {nextDonationPreview}
                  </p>
                )}
              </div>
            )}
          </div>

          {touched.lastDonationDate && !donationStatus && (
            <p className="text-xs text-crimson mt-2 flex items-center gap-2">
              <AlertCircle className="w-4 h-4" />
              Please select an option
            </p>
          )}
        </fieldset>
      </div>

      {/* Notice for declined health declaration */}
      {formData.healthDeclarationOk === false && (
        <div className="glass p-4 rounded-2xl border border-gold/30">
          <div className="flex items-start gap-3">
            <AlertCircle className="w-5 h-5 text-gold flex-shrink-0 mt-0.5" />
            <div className="text-sm">
              <p className="font-medium text-gold mb-1">Alerts will remain off</p>
              <p className="text-white/80">
                You can still complete registration and set up your profile. You will not receive
                urgent blood requests until you confirm you meet the health requirements.
              </p>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};