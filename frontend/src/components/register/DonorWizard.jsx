import { useState } from 'react';
import { ArrowRight } from 'lucide-react';
import { AccountStep } from './AccountStep';
import { ProfileStep } from './ProfileStep';
import { HealthStep } from './HealthStep';
import { LocationStep } from './LocationStep';

export const DonorWizard = ({ formData, setFormData, fieldErrors, onSubmit, onLocationPicker, loading }) => {
  const [step, setStep] = useState(1);
  const [showPassword, setShowPassword] = useState(false);

  const handleNext = () => setStep(step + 1);
  const handleBack = () => setStep(step - 1);

  return (
    <>
      <div className="mb-6">
        <div className="flex gap-2">
          {[1, 2, 3, 4].map((s) => (
            <div
              key={s}
              className={`h-2 flex-1 rounded-full transition-all ${
                s <= step ? 'bg-gold' : 'bg-white/20'
              }`}
            />
          ))}
        </div>
        <p className="text-sm text-white/60 mt-2">Step {step} of 4</p>
      </div>

      {step === 1 && (
        <AccountStep 
          formData={formData} 
          setFormData={setFormData} 
          fieldErrors={fieldErrors}
          showPassword={showPassword}
          setShowPassword={setShowPassword}
        />
      )}

      {step === 2 && <ProfileStep formData={formData} setFormData={setFormData} fieldErrors={fieldErrors} />}
      {step === 3 && <HealthStep formData={formData} setFormData={setFormData} />}
      {step === 4 && <LocationStep formData={formData} onLocationClick={onLocationPicker} />}

      <div className="flex gap-3 mt-6">
        {step > 1 && <button onClick={handleBack} className="btn-secondary flex-1">Back</button>}
        {step < 4 ? (
          <button onClick={handleNext} className="btn-primary flex-1 flex items-center justify-center gap-2">
            Next <ArrowRight className="w-5 h-5" />
          </button>
        ) : (
          <button
            onClick={onSubmit}
            disabled={loading || !formData.healthDeclarationOk}
            className="btn-primary flex-1"
          >
            {loading ? 'Creating Account...' : 'Complete Registration'}
          </button>
        )}
      </div>
    </>
  );
};