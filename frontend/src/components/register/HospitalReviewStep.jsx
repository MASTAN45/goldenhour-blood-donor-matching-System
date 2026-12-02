/**
 * Hospital Review Step - show all entered data for confirmation.
 */

import { Building2, Mail, Phone, MapPin, FileText, CheckCircle } from 'lucide-react';

export const HospitalReviewStep = ({ formData, confirmPassword }) => {
  const BLOOD_TYPES = {
    GOVERNMENT: 'Government',
    PRIVATE: 'Private',
    TRUST: 'Trust',
    BLOOD_BANK: 'Blood Bank'
  };

  return (
    <div className="space-y-4">
      <h3 className="text-xl font-bold mb-4">Review & Submit</h3>

      <div className="glass p-4 rounded-2xl border border-gold/30">
        <div className="flex items-start gap-3">
          <CheckCircle className="w-5 h-5 text-gold flex-shrink-0 mt-0.5" />
          <div className="text-sm">
            <p className="font-medium text-gold mb-1">Pending verification</p>
            <p className="text-white/80">
              After submitting, an admin will verify your hospital details and location.
              You will receive an email when your registration is approved.
            </p>
          </div>
        </div>
      </div>

      <div className="space-y-3">
        <ReviewSection icon={<Mail className="w-5 h-5" />} title="Account">
          <ReviewItem label="Email" value={formData.email} />
          <ReviewItem label="Phone" value={formData.phone} />
          <ReviewItem label="Password" value="••••••••" />
        </ReviewSection>

        <ReviewSection icon={<Building2 className="w-5 h-5" />} title="Hospital Details">
          <ReviewItem label="Name" value={formData.hospitalName} />
          <ReviewItem label="Type" value={BLOOD_TYPES[formData.type] || formData.type} />
          <ReviewItem label="Registration No" value={formData.registrationNo} />
          <ReviewItem label="24x7 Emergency" value={formData.is24x7 ? 'Yes' : 'No'} />
          {formData.bloodBankPhone && (
            <ReviewItem label="Blood Bank Phone" value={formData.bloodBankPhone} />
          )}
        </ReviewSection>

        <ReviewSection icon={<MapPin className="w-5 h-5" />} title="Address & Location">
          <ReviewItem label="Address" value={formData.address} />
          <ReviewItem 
            label="City, State" 
            value={`${formData.city}, ${formData.state}`} 
          />
          <ReviewItem label="Pincode" value={formData.pincode} />
          <ReviewItem 
            label="Coordinates" 
            value={`${formData.latitude?.toFixed(6)}, ${formData.longitude?.toFixed(6)}`} 
          />
        </ReviewSection>
      </div>

      <div className="glass p-4 rounded-2xl border border-white/10">
        <p className="text-xs text-white/60 mb-2">
          <strong>What the admin verifies:</strong>
        </p>
        <ul className="text-xs text-white/60 space-y-1 list-disc list-inside">
          <li>Hospital registration number is valid</li>
          <li>Location pin matches the registered address</li>
          <li>Contact details are accurate</li>
          <li>Hospital type is correctly categorized</li>
        </ul>
      </div>

      <div className="text-xs text-white/60 text-center">
        By submitting, you confirm that all information provided is accurate and complete.
      </div>
    </div>
  );
};

const ReviewSection = ({ icon, title, children }) => (
  <div className="glass p-4 rounded-2xl">
    <div className="flex items-center gap-2 mb-3">
      <div className="text-gold">{icon}</div>
      <h4 className="font-medium">{title}</h4>
    </div>
    <div className="space-y-2">
      {children}
    </div>
  </div>
);

const ReviewItem = ({ label, value }) => (
  <div className="flex justify-between text-sm">
    <span className="text-white/60">{label}:</span>
    <span className="text-white font-medium text-right ml-4">{value}</span>
  </div>
);
