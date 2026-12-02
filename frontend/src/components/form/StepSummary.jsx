/**
 * Step summary component showing validation errors.
 * Implements PROMPT 3 A0 requirements: summary at top with links to problem fields.
 */

import { AlertCircle } from 'lucide-react';
import { useEffect } from 'react';

export const StepSummary = ({ 
  errors, 
  summary, 
  onFieldClick, 
  summaryRef,
  ariaLive = true 
}) => {
  if (!errors || Object.keys(errors).length === 0) {
    return null;
  }

  const fieldLabels = {
    email: 'Email',
    phone: 'Mobile number',
    password: 'Password',
    confirmPassword: 'Password confirmation',
    fullName: 'Full name',
    dateOfBirth: 'Date of birth',
    gender: 'Gender',
    weightKg: 'Weight',
    bloodGroup: 'Blood group',
    healthDeclarationOk: 'Health declaration',
    lastDonationDate: 'Last donation date',
    neverDonated: 'Donation history',
    location: 'Location',
    hospitalName: 'Hospital name',
    type: 'Hospital type',
    registrationNo: 'Registration number',
    address: 'Address',
    city: 'City',
    state: 'State',
    pincode: 'Pincode',
    latitude: 'Location',
    longitude: 'Location'
  };

  const errorFields = Object.keys(errors);

  return (
    <div 
      ref={summaryRef}
      className="mb-4 p-4 rounded-2xl bg-crimson/10 border border-crimson/30"
      role="alert"
      aria-live={ariaLive ? "assertive" : "off"}
    >
      <div className="flex items-start gap-3">
        <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
        <div className="flex-1">
          <p className="font-medium text-crimson mb-2">
            {summary}
          </p>
          <ul className="space-y-1">
            {errorFields.map(field => (
              <li key={field}>
                <button
                  type="button"
                  onClick={() => onFieldClick && onFieldClick(field)}
                  className="text-sm text-crimson hover:text-crimson/80 underline text-left"
                >
                  {fieldLabels[field] || field}: {errors[field]}
                </button>
              </li>
            ))}
          </ul>
        </div>
      </div>
    </div>
  );
};
