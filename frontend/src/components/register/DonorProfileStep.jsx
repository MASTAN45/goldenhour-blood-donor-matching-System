/**
 * Donor Profile Step with all required fields.
 * Implements PROMPT 3 A0 requirements.
 */

import { FormField } from '../form/FormField';
import { GenderSegment } from '../form/GenderSegment';

const BLOOD_GROUPS = [
  { value: 'A_POSITIVE', label: 'A+' },
  { value: 'A_NEGATIVE', label: 'A-' },
  { value: 'B_POSITIVE', label: 'B+' },
  { value: 'B_NEGATIVE', label: 'B-' },
  { value: 'AB_POSITIVE', label: 'AB+' },
  { value: 'AB_NEGATIVE', label: 'AB-' },
  { value: 'O_POSITIVE', label: 'O+' },
  { value: 'O_NEGATIVE', label: 'O-' }
];


export const DonorProfileStep = ({
  formData,
  onChange,
  onBlur,
  errors,
  touched,
  focusField
}) => {
  return (
    <div className="space-y-4">
      <FormField
        label="Full Name"
        name="fullName"
        type="text"
        value={formData.fullName}
        onChange={(value) => onChange('fullName', value)}
        onBlur={() => onBlur('fullName')}
        error={errors.fullName}
        touched={touched.fullName}
        required
        placeholder="Enter your full name"
        autoFocus={focusField === 'fullName'}
        helpText="2-60 characters, letters only"
      />

      <FormField
        label="Date of Birth"
        name="dateOfBirth"
        type="date"
        value={formData.dateOfBirth}
        onChange={(value) => onChange('dateOfBirth', value)}
        onBlur={() => onBlur('dateOfBirth')}
        error={errors.dateOfBirth}
        touched={touched.dateOfBirth}
        required
        autoFocus={focusField === 'dateOfBirth'}
        helpText="You must be 18-65 years old to donate"
      />

      <div>
        <label className="block text-sm mb-2">
          Gender
          <span className="text-crimson ml-1" aria-label="required">*</span>
        </label>
        <GenderSegment
          value={formData.gender}
          onChange={(val) => { onChange('gender', val); onBlur('gender'); }}
          id="gender-segment"
          error={touched.gender && errors.gender ? errors.gender : undefined}
        />
      </div>

      <FormField
        label="Weight (kg)"
        name="weightKg"
        type="number"
        value={formData.weightKg}
        onChange={(value) => onChange('weightKg', value)}
        onBlur={() => onBlur('weightKg')}
        error={errors.weightKg}
        touched={touched.weightKg}
        required
        placeholder="50"
        autoFocus={focusField === 'weightKg'}
        helpText="Minimum weight for blood donation is 45 kg"
      />

      <div>
        <fieldset>
          <legend className="block text-sm mb-3">
            Blood Group
            <span className="text-crimson ml-1" aria-label="required">*</span>
          </legend>
          <div className="grid grid-cols-4 gap-2">
            {BLOOD_GROUPS.map(bg => {
              const isSelected = formData.bloodGroup === bg.value;
              const inputId = `bloodGroup-${bg.value}`;
              return (
                <label
                  key={bg.value}
                  htmlFor={inputId}
                  className={`
                    flex items-center justify-center
                    glass px-4 py-3 rounded-xl
                    cursor-pointer transition-all
                    border-2
                    ${isSelected 
                      ? 'border-crimson bg-crimson/10 dark:bg-crimson/20' 
                      : 'border-transparent hover:border-crimson/30'
                    }
                    focus-within:ring-2 focus-within:ring-crimson/50 focus-within:ring-offset-2
                    focus-within:ring-offset-background
                  `}
                >
                  <input
                    type="radio"
                    id={inputId}
                    name="bloodGroup"
                    value={bg.value}
                    checked={isSelected}
                    onChange={(e) => onChange('bloodGroup', e.target.value)}
                    onBlur={() => onBlur('bloodGroup')}
                    className="sr-only"
                    required
                    aria-required="true"
                    aria-invalid={touched.bloodGroup && errors.bloodGroup}
                    autoFocus={focusField === 'bloodGroup' && bg.value === BLOOD_GROUPS[0].value}
                  />
                  <span className={`text-sm font-medium ${isSelected ? 'text-crimson' : ''}`}>
                    {bg.label}
                  </span>
                </label>
              );
            })}
          </div>
          {touched.bloodGroup && errors.bloodGroup && (
            <p className="text-xs text-crimson mt-2">{errors.bloodGroup}</p>
          )}
        </fieldset>
      </div>
    </div>
  );
};
