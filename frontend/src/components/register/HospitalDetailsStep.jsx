/**
 * Hospital Details Step with all required hospital information.
 */

import { FormField } from '../form/FormField';

const HOSPITAL_TYPES = [
  { value: 'GOVERNMENT', label: 'Government' },
  { value: 'PRIVATE', label: 'Private' },
  { value: 'TRUST', label: 'Trust' },
  { value: 'BLOOD_BANK', label: 'Blood Bank' },
  { value: 'OTHER', label: 'Other' }
];

export const HospitalDetailsStep = ({
  formData,
  onChange,
  onBlur,
  errors,
  touched,
  checking,
  available,
  taken,
  focusField
}) => {
  const takenRegNoError = taken.registrationNo ? 'This registration number is already taken.' : null;
  const takenNameError = taken.hospitalName ? 'A hospital with this name already exists in this city.' : null;

  return (
    <div className="space-y-4">
      <FormField
        label="Hospital Name"
        name="hospitalName"
        type="text"
        value={formData.hospitalName}
        onChange={(value) => onChange('hospitalName', value)}
        onBlur={() => onBlur('hospitalName')}
        error={errors.hospitalName || takenNameError}
        touched={touched.hospitalName}
        required
        checking={checking.hospitalName}
        available={available.hospitalName}
        placeholder="Enter hospital name"
        autoFocus={focusField === 'hospitalName'}
        helpText="Official registered name, 3-120 characters"
      />

      <div>
        <label htmlFor="type" className="block text-sm mb-2">
          Hospital Type<span className="text-crimson ml-1">*</span>
        </label>
        <select
          id="type"
          value={formData.type || ''}
          onChange={(e) => onChange('type', e.target.value)}
          onBlur={() => onBlur('type')}
          className={`w-full glass px-4 py-3 rounded-2xl [color-scheme:light] dark:[color-scheme:dark] ${
            touched.type && errors.type ? 'border border-crimson/50' : ''
          }`}
          style={{
            backgroundColor: 'var(--glass-bg)',
            color: 'var(--text-primary)'
          }}
          required
          autoFocus={focusField === 'type'}
        >
          <option value="" style={{ backgroundColor: 'var(--glass-bg)', color: 'var(--text-primary)' }}>Select type</option>
          {HOSPITAL_TYPES.map(t => (
            <option key={t.value} value={t.value} style={{ backgroundColor: 'var(--glass-bg)', color: 'var(--text-primary)' }}>{t.label}</option>
          ))}
        </select>
        {touched.type && errors.type && (
          <p className="text-xs text-crimson mt-1">{errors.type}</p>
        )}
      </div>

      <FormField
        label="Registration Number"
        name="registrationNo"
        type="text"
        value={formData.registrationNo}
        onChange={(value) => onChange('registrationNo', value)}
        onBlur={() => onBlur('registrationNo')}
        error={errors.registrationNo || takenRegNoError}
        touched={touched.registrationNo}
        required
        checking={checking.registrationNo}
        available={available.registrationNo}
        placeholder="ABC/2023/12345"
        autoFocus={focusField === 'registrationNo'}
        helpText="5-30 characters (letters, numbers, /, -)"
      />

      <div className="grid grid-cols-2 gap-3">
        <div>
          <label className="flex items-center gap-2 text-sm mb-2">
            <input
              type="checkbox"
              checked={formData.is24x7 || false}
              onChange={(e) => onChange('is24x7', e.target.checked)}
              className="w-4 h-4 rounded"
            />
            <span>24x7 Emergency</span>
            <span className="text-white/40">(optional)</span>
          </label>
        </div>
      </div>

      <FormField
        label="Address"
        name="address"
        type="text"
        value={formData.address}
        onChange={(value) => onChange('address', value)}
        onBlur={() => onBlur('address')}
        error={errors.address}
        touched={touched.address}
        required
        placeholder="Street address, landmarks"
        autoFocus={focusField === 'address'}
        helpText="Minimum 10 characters"
      />

      <div className="grid grid-cols-2 gap-3">
        <FormField
          label="City"
          name="city"
          type="text"
          value={formData.city}
          onChange={(value) => onChange('city', value)}
          onBlur={() => onBlur('city')}
          error={errors.city}
          touched={touched.city}
          required
          placeholder="Ongole"
          autoFocus={focusField === 'city'}
        />

        <FormField
          label="State"
          name="state"
          type="text"
          value={formData.state}
          onChange={(value) => onChange('state', value)}
          onBlur={() => onBlur('state')}
          error={errors.state}
          touched={touched.state}
          required
          placeholder="Andhra Pradesh"
          autoFocus={focusField === 'state'}
        />
      </div>

      <FormField
        label="Pincode"
        name="pincode"
        type="text"
        value={formData.pincode}
        onChange={(value) => onChange('pincode', value)}
        onBlur={() => onBlur('pincode')}
        error={errors.pincode}
        touched={touched.pincode}
        required
        placeholder="523001"
        autoFocus={focusField === 'pincode'}
        helpText="6-digit pincode"
      />

      <FormField
        label="Blood Bank / Emergency Phone"
        name="bloodBankPhone"
        type="tel"
        value={formData.bloodBankPhone || ''}
        onChange={(value) => onChange('bloodBankPhone', value)}
        onBlur={() => onBlur('bloodBankPhone')}
        error={errors.bloodBankPhone}
        touched={touched.bloodBankPhone}
        placeholder="+91"
        autoFocus={focusField === 'bloodBankPhone'}
        helpText="Optional: Direct blood bank or emergency contact number"
      />
    </div>
  );
};
