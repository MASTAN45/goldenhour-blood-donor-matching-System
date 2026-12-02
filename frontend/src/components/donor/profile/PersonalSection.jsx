import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Edit2, Save, X, CheckCircle, AlertCircle } from 'lucide-react';
import { donor } from '../../../lib/api';
import { useToast } from '../../Toast';
import { validateName, validateDateOfBirth, validateWeight, validatePhone } from '../../../lib/formValidation';

export const PersonalSection = () => {
  const [editing, setEditing] = useState(false);
  const [formData, setFormData] = useState({});
  const [fieldErrors, setFieldErrors] = useState({});
  const queryClient = useQueryClient();
  const toast = useToast();

  const { data: profile, isLoading } = useQuery({
    queryKey: ['donor-profile'],
    queryFn: () => donor.getProfile()
  });

  const updateMutation = useMutation({
    mutationFn: (data) => donor.updateProfile(data),
    onSuccess: () => {
      queryClient.invalidateQueries(['donor-profile']);
      queryClient.invalidateQueries(['donor-me']);
      toast('Profile updated', 'success');
      setEditing(false);
      setFieldErrors({});
    },
    onError: (err) => {
      if (err.fieldErrors) {
        setFieldErrors(err.fieldErrors);
      }
      toast(err.message || 'Update failed', 'error');
    }
  });

  if (isLoading) {
    return (
      <div className="glass p-6 rounded-2xl">
        <div className="skeleton h-6 w-48 rounded-xl mb-4" />
        <div className="grid md:grid-cols-2 gap-4">
          {[1, 2, 3, 4, 5, 6].map(i => <div key={i} className="skeleton h-10 rounded-xl" />)}
        </div>
      </div>
    );
  }

  if (!profile) {
    return (
      <div className="glass p-6 rounded-2xl text-center">
        <p className="text-white/50 text-sm">Could not load profile data.</p>
        <button onClick={() => queryClient.invalidateQueries(['donor-profile'])} className="btn-secondary text-xs mt-3">
          Retry
        </button>
      </div>
    );
  }

  const handleEdit = () => {
    setFormData({
      fullName: profile.fullName || '',
      dateOfBirth: profile.dateOfBirth || '',
      weightKg: profile.weightKg || '',
      phone: profile.phone || '',
      emergencyContactName: profile.emergencyContactName || '',
      emergencyContactPhone: profile.emergencyContactPhone || ''
    });
    setFieldErrors({});
    setEditing(true);
  };

  const handleSave = () => {
    const errors = {};
    const nameErr = validateName(formData.fullName);
    if (nameErr) errors.fullName = nameErr;

    const dobErr = validateDateOfBirth(formData.dateOfBirth);
    if (dobErr) errors.dateOfBirth = dobErr;

    const weightErr = validateWeight(formData.weightKg);
    if (weightErr) errors.weightKg = weightErr;

    if (formData.phone && formData.phone !== profile.phone) {
      const phoneErr = validatePhone(formData.phone);
      if (phoneErr) errors.phone = phoneErr;
    }

    const eName = (formData.emergencyContactName || '').trim();
    const ePhone = (formData.emergencyContactPhone || '').trim();
    if ((eName && !ePhone) || (!eName && ePhone)) {
      errors.emergencyContact = 'Both emergency contact name and phone must be provided, or both left blank';
    } else if (ePhone) {
      const ePhoneErr = validatePhone(ePhone);
      if (ePhoneErr) errors.emergencyContactPhone = ePhoneErr;
    }

    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      toast('Please fix validation errors', 'error');
      return;
    }

    // Construct partial diff
    const diff = {};
    if (formData.fullName !== profile.fullName) diff.fullName = formData.fullName.trim();
    if (formData.dateOfBirth !== profile.dateOfBirth) diff.dateOfBirth = formData.dateOfBirth;
    if (parseFloat(formData.weightKg) !== parseFloat(profile.weightKg)) diff.weightKg = parseFloat(formData.weightKg);
    if (formData.phone && formData.phone !== profile.phone) diff.phone = formData.phone.trim();
    if (eName !== (profile.emergencyContactName || '')) diff.emergencyContactName = eName;
    if (ePhone !== (profile.emergencyContactPhone || '')) diff.emergencyContactPhone = ePhone;

    if (Object.keys(diff).length === 0) {
      toast('No changes to save', 'info');
      setEditing(false);
      return;
    }

    setFieldErrors({});
    updateMutation.mutate(diff);
  };

  const GENDER_LABELS = { MALE: 'Male', FEMALE: 'Female', OTHER: 'Other' };

  return (
    <div className="glass p-6 rounded-2xl space-y-6">
      <div className="flex items-center justify-between">
        <h2 className="text-xl font-bold">Personal Information</h2>
        {!editing ? (
          <button onClick={handleEdit} className="btn-secondary flex items-center gap-2">
            <Edit2 className="w-4 h-4" />
            Edit
          </button>
        ) : (
          <div className="flex gap-2">
            <button onClick={() => { setEditing(false); setFieldErrors({}); }} className="btn-secondary flex items-center gap-2">
              <X className="w-4 h-4" />
              Cancel
            </button>
            <button onClick={handleSave} disabled={updateMutation.isPending} className="btn-primary flex items-center gap-2">
              <Save className="w-4 h-4" />
              {updateMutation.isPending ? 'Saving...' : 'Save'}
            </button>
          </div>
        )}
      </div>

      {!editing ? (
        <div className="grid md:grid-cols-2 gap-4">
          <ProfileField label="Full Name" value={profile.fullName} />
          <ProfileField label="Date of Birth" value={profile.dateOfBirth || 'Not set'} />
          <ProfileField label="Gender" value={GENDER_LABELS[profile.gender] || profile.gender} />
          <ProfileField label="Weight" value={profile.weightKg ? `${profile.weightKg} kg` : 'Not set'} />
          <ProfileField label="Phone" value={profile.phone || 'Not set'} />
          <ProfileField 
            label="Email" 
            value={profile.email}
            badge={profile.emailVerified ? <span className="text-xs text-green-500 flex items-center gap-1"><CheckCircle className="w-3 h-3" />Verified</span> : null}
          />
          <ProfileField label="Emergency Contact Name" value={profile.emergencyContactName || 'Not set'} />
          <ProfileField label="Emergency Contact Phone" value={profile.emergencyContactPhone || 'Not set'} />
        </div>
      ) : (
        <div className="grid md:grid-cols-2 gap-4">
          <div>
            <label className="block text-sm mb-2">Full Name<span className="text-crimson ml-1">*</span></label>
            <input
              type="text"
              value={formData.fullName}
              onChange={(e) => {
                setFormData({ ...formData, fullName: e.target.value });
                if (fieldErrors.fullName) setFieldErrors({ ...fieldErrors, fullName: null });
              }}
              className={`w-full glass px-4 py-2 rounded-xl ${fieldErrors.fullName ? 'border border-crimson' : ''}`}
            />
            {fieldErrors.fullName && <p className="text-xs text-crimson mt-1">{fieldErrors.fullName}</p>}
          </div>

          <div>
            <label className="block text-sm mb-2">Date of Birth<span className="text-crimson ml-1">*</span></label>
            <input
              type="date"
              value={formData.dateOfBirth}
              onChange={(e) => {
                setFormData({ ...formData, dateOfBirth: e.target.value });
                if (fieldErrors.dateOfBirth) setFieldErrors({ ...fieldErrors, dateOfBirth: null });
              }}
              className={`w-full glass px-4 py-2 rounded-xl ${fieldErrors.dateOfBirth ? 'border border-crimson' : ''}`}
            />
            {fieldErrors.dateOfBirth && <p className="text-xs text-crimson mt-1">{fieldErrors.dateOfBirth}</p>}
          </div>

          <div>
            <label className="block text-sm mb-2">Weight (kg)<span className="text-crimson ml-1">*</span></label>
            <input
              type="number"
              step="0.5"
              value={formData.weightKg}
              onChange={(e) => {
                setFormData({ ...formData, weightKg: e.target.value });
                if (fieldErrors.weightKg) setFieldErrors({ ...fieldErrors, weightKg: null });
              }}
              className={`w-full glass px-4 py-2 rounded-xl ${fieldErrors.weightKg ? 'border border-crimson' : ''}`}
            />
            {fieldErrors.weightKg && <p className="text-xs text-crimson mt-1">{fieldErrors.weightKg}</p>}
          </div>

          <div>
            <label className="block text-sm mb-2">Gender</label>
            <input
              type="text"
              value={GENDER_LABELS[profile.gender] || profile.gender}
              disabled
              className="w-full glass px-4 py-2 rounded-xl opacity-50 cursor-not-allowed"
            />
          </div>

          <div>
            <label className="block text-sm mb-2">Phone</label>
            <input
              type="tel"
              value={formData.phone}
              onChange={(e) => {
                setFormData({ ...formData, phone: e.target.value });
                if (fieldErrors.phone) setFieldErrors({ ...fieldErrors, phone: null });
              }}
              className={`w-full glass px-4 py-2 rounded-xl ${fieldErrors.phone ? 'border border-crimson' : ''}`}
            />
            {fieldErrors.phone && <p className="text-xs text-crimson mt-1">{fieldErrors.phone}</p>}
          </div>

          <div>
            <label className="block text-sm mb-2">Email (read-only)</label>
            <input
              type="email"
              value={profile.email}
              disabled
              className="w-full glass px-4 py-2 rounded-xl opacity-50 cursor-not-allowed"
            />
          </div>

          <div>
            <label className="block text-sm mb-2">Emergency Contact Name</label>
            <input
              type="text"
              value={formData.emergencyContactName}
              onChange={(e) => {
                setFormData({ ...formData, emergencyContactName: e.target.value });
                if (fieldErrors.emergencyContact) setFieldErrors({ ...fieldErrors, emergencyContact: null });
              }}
              className={`w-full glass px-4 py-2 rounded-xl ${fieldErrors.emergencyContact ? 'border border-crimson' : ''}`}
              placeholder="Name"
            />
            {fieldErrors.emergencyContact && <p className="text-xs text-crimson mt-1">{fieldErrors.emergencyContact}</p>}
          </div>

          <div>
            <label className="block text-sm mb-2">Emergency Contact Phone</label>
            <input
              type="tel"
              value={formData.emergencyContactPhone}
              onChange={(e) => {
                setFormData({ ...formData, emergencyContactPhone: e.target.value });
                if (fieldErrors.emergencyContact || fieldErrors.emergencyContactPhone) {
                  setFieldErrors({ ...fieldErrors, emergencyContact: null, emergencyContactPhone: null });
                }
              }}
              className={`w-full glass px-4 py-2 rounded-xl ${fieldErrors.emergencyContactPhone ? 'border border-crimson' : ''}`}
              placeholder="+91"
            />
            {fieldErrors.emergencyContactPhone && <p className="text-xs text-crimson mt-1">{fieldErrors.emergencyContactPhone}</p>}
          </div>
        </div>
      )}
    </div>
  );
};

const ProfileField = ({ label, value, badge }) => (
  <div>
    <div className="text-sm text-white/60 mb-1">{label}</div>
    <div className="font-medium flex items-center gap-2">
      {value}
      {badge}
    </div>
  </div>
);
