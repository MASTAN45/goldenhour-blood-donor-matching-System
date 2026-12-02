import { useState, useEffect } from 'react';
import { validateName, validateAge, validateWeight } from '../../lib/validation';

export const ProfileStep = ({ formData, setFormData }) => {
  const [errors, setErrors] = useState({});
  const [touched, setTouched] = useState({});

  const today = new Date();
  const minDate = new Date(today.getFullYear() - 65, today.getMonth(), today.getDate())
    .toISOString().split('T')[0];
  const maxDate = new Date(today.getFullYear() - 18, today.getMonth(), today.getDate())
    .toISOString().split('T')[0];

  useEffect(() => {
    if (touched.fullName && formData.fullName) {
      setErrors(prev => ({ ...prev, fullName: validateName(formData.fullName) }));
    }
  }, [formData.fullName, touched.fullName]);

  useEffect(() => {
    if (touched.dateOfBirth && formData.dateOfBirth) {
      setErrors(prev => ({ ...prev, dateOfBirth: validateAge(formData.dateOfBirth) }));
    }
  }, [formData.dateOfBirth, touched.dateOfBirth]);

  useEffect(() => {
    if (touched.weightKg && formData.weightKg) {
      setErrors(prev => ({ ...prev, weightKg: validateWeight(formData.weightKg) }));
    }
  }, [formData.weightKg, touched.weightKg]);

  return (
    <div className="space-y-4">
      <h2 className="text-2xl font-bold mb-6">Your Profile</h2>

      <div>
        <label className="block text-sm mb-2">Full Name</label>
        <input
          type="text"
          value={formData.fullName}
          onChange={(e) => {
            setFormData({ ...formData, fullName: e.target.value });
            setTouched({ ...touched, fullName: true });
          }}
          className={`w-full glass px-4 py-3 rounded-2xl ${
            errors.fullName ? 'border-crimson/50' : ''
          }`}
          aria-invalid={!!errors.fullName}
        />
        {errors.fullName && (
          <p className="text-xs text-crimson mt-1">{errors.fullName}</p>
        )}
      </div>

      <div className="grid md:grid-cols-2 gap-4">
        <div>
          <label className="block text-sm mb-2">Date of Birth</label>
          <input
            type="date"
            value={formData.dateOfBirth}
            onChange={(e) => {
              setFormData({ ...formData, dateOfBirth: e.target.value });
              setTouched({ ...touched, dateOfBirth: true });
            }}
            min={minDate}
            max={maxDate}
            className={`w-full glass px-4 py-3 rounded-2xl ${
              errors.dateOfBirth ? 'border-crimson/50' : ''
            }`}
            aria-invalid={!!errors.dateOfBirth}
          />
          {errors.dateOfBirth && (
            <p className="text-xs text-crimson mt-1">{errors.dateOfBirth}</p>
          )}
        </div>

        <div>
          <label className="block text-sm mb-2">Gender</label>
          <select
            value={formData.gender}
            onChange={(e) => setFormData({ ...formData, gender: e.target.value })}
            className="w-full glass px-4 py-3 rounded-2xl"
          >
            <option value="MALE">Male</option>
            <option value="FEMALE">Female</option>
            <option value="OTHER">Other</option>
          </select>
        </div>
      </div>

      <div className="grid md:grid-cols-2 gap-4">
        <div>
          <label className="block text-sm mb-2">Weight (kg)</label>
          <input
            type="number"
            value={formData.weightKg}
            onChange={(e) => {
              setFormData({ ...formData, weightKg: e.target.value });
              setTouched({ ...touched, weightKg: true });
            }}
            min="30"
            max="200"
            className={`w-full glass px-4 py-3 rounded-2xl ${
              errors.weightKg ? 'border-crimson/50' : ''
            }`}
            aria-invalid={!!errors.weightKg}
          />
          {errors.weightKg && (
            <p className="text-xs text-crimson mt-1">{errors.weightKg}</p>
          )}
          {formData.weightKg && formData.weightKg < 50 && !errors.weightKg && (
            <p className="text-xs text-white/60 mt-1">
              You can register, but donation needs at least 50 kg
            </p>
          )}
        </div>

        <div>
          <label className="block text-sm mb-2">Blood Group</label>
          <select
            value={formData.bloodGroup}
            onChange={(e) => setFormData({ ...formData, bloodGroup: e.target.value })}
            className="w-full glass px-4 py-3 rounded-2xl"
          >
            <option value="O_POSITIVE">O+</option>
            <option value="O_NEGATIVE">O-</option>
            <option value="A_POSITIVE">A+</option>
            <option value="A_NEGATIVE">A-</option>
            <option value="B_POSITIVE">B+</option>
            <option value="B_NEGATIVE">B-</option>
            <option value="AB_POSITIVE">AB+</option>
            <option value="AB_NEGATIVE">AB-</option>
          </select>
        </div>
      </div>
    </div>
  );
};