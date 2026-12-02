/**
 * Hospital registration wizard with A0 gating + pose-to-pose step transitions and shake feedback.
 */
import { useState, useRef } from 'react';
import { ArrowRight } from 'lucide-react';
import { motion, AnimatePresence } from 'framer-motion';
import { useWizardGating } from '../../hooks/useWizardGating';
import { useAvailability } from '../../hooks/useAvailability';
import { StepIndicator } from '../form/StepIndicator';
import { StepSummary } from '../form/StepSummary';
import { ProgressHint } from '../form/ProgressHint';
import { HospitalAccountStep } from './HospitalAccountStep';
import { HospitalDetailsStep } from './HospitalDetailsStep';
import { HospitalLocationStep } from './HospitalLocationStep';
import { HospitalReviewStep } from './HospitalReviewStep';
import { getStepSlideVariants, getShakeKeyframes, useReducedMotionSafe } from '../../motion';

const HOSPITAL_STEPS = [
  { name: 'Account', required: ['email', 'phone', 'password', 'confirmPassword'] },
  {
    name: 'Hospital Details',
    required: ['hospitalName', 'type', 'registrationNo', 'address', 'city', 'state', 'pincode'],
  },
  { name: 'Location', required: ['latitude', 'longitude'] },
  { name: 'Review', required: [] },
];

export const HospitalWizardNew = ({ formData, setFormData, onSubmit, loading }) => {
  const [touchedFields, setTouchedFields] = useState({});
  const { checking, available, taken, checkAvailability } = useAvailability();
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const prevStepRef = useRef(0);
  const reduced = useReducedMotionSafe();

  const gating = useWizardGating(
    HOSPITAL_STEPS,
    { ...formData, confirmPassword },
    false
  );

  const direction = gating.currentStep >= prevStepRef.current ? 1 : -1;
  prevStepRef.current = gating.currentStep;
  const stepVariants = getStepSlideVariants(direction, reduced);

  const currentErrors = gating.getCurrentStepErrors();
  const stepProgress = gating.getStepProgress();

  const handleFieldChange = (field, value) => {
    setFormData({ ...formData, [field]: value });
    setTouchedFields({ ...touchedFields, [field]: true });

    if (field === 'email' && value && value.includes('@')) {
      checkAvailability({ email: value.trim().toLowerCase() });
    } else if (field === 'phone' && value && value.length >= 10) {
      checkAvailability({ phone: value });
    } else if (field === 'registrationNo' && value && value.length >= 5) {
      checkAvailability({ registrationNo: value.trim() });
    } else if ((field === 'hospitalName' || field === 'city') && formData.hospitalName && formData.city) {
      checkAvailability({
        hospitalName: formData.hospitalName.trim(),
        city: field === 'city' ? value.trim() : formData.city.trim(),
      });
    }

    gating.clearFieldError(field);
  };

  const handleFieldBlur = (field) => {
    setTouchedFields({ ...touchedFields, [field]: true });
    gating.touchField(field);
  };

  const handleNext = () => {
    gating.handleNext(taken, checking);
  };

  const handleSubmit = async () => {
    const validation = gating.validateAllSteps();
    if (!validation.valid) return;

    const hasTaken = Object.values(taken).some(Boolean);
    if (hasTaken) {
      gating.handleNext(taken, {});
      return;
    }

    setSubmitting(true);
    try {
      await onSubmit();
    } catch (error) {
      if (error.details) {
        gating.handleServerErrors(error.details);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleFieldFocus = (field) => {
    const element = document.getElementById(field);
    if (element) {
      element.focus();
      element.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }
  };

  const validation = gating.validateCurrentStep(checking);

  return (
    <motion.div animate={gating.showShake ? getShakeKeyframes(reduced) : { x: 0 }}>
      <h2 className="text-2xl font-bold mb-6">Register Hospital</h2>

      <StepIndicator
        steps={HOSPITAL_STEPS}
        currentStep={gating.currentStep}
        maxReachedStep={gating.maxReachedStep}
        onStepClick={gating.handleStepClick}
      />

      {currentErrors && Object.keys(currentErrors).length > 0 && (
        <StepSummary
          errors={currentErrors}
          summary={validation.summary}
          onFieldClick={handleFieldFocus}
          summaryRef={gating.summaryRef}
        />
      )}

      <AnimatePresence mode="wait">
        <motion.div
          key={`hospital-step-${gating.currentStep}`}
          initial={stepVariants.initial}
          animate={stepVariants.animate}
          exit={stepVariants.exit}
          className="space-y-4"
        >
          {gating.currentStep === 0 && (
            <HospitalAccountStep
              formData={formData}
              confirmPassword={confirmPassword}
              setConfirmPassword={setConfirmPassword}
              onChange={handleFieldChange}
              onBlur={handleFieldBlur}
              errors={currentErrors}
              touched={touchedFields}
              checking={checking}
              available={available}
              taken={taken}
              focusField={gating.focusField}
            />
          )}

          {gating.currentStep === 1 && (
            <HospitalDetailsStep
              formData={formData}
              onChange={handleFieldChange}
              onBlur={handleFieldBlur}
              errors={currentErrors}
              touched={touchedFields}
              checking={checking}
              available={available}
              taken={taken}
              focusField={gating.focusField}
            />
          )}

          {gating.currentStep === 2 && (
            <HospitalLocationStep
              formData={formData}
              onChange={handleFieldChange}
              errors={currentErrors}
              focusField={gating.focusField}
            />
          )}

          {gating.currentStep === 3 && (
            <HospitalReviewStep formData={formData} confirmPassword={confirmPassword} />
          )}
        </motion.div>
      </AnimatePresence>

      <div className="mt-6 space-y-3">
        {stepProgress && <ProgressHint completed={stepProgress.completed} total={stepProgress.total} />}

        <div className="flex gap-3">
          {gating.currentStep > 0 && (
            <button onClick={gating.handleBack} className="btn-secondary flex-1">
              Back
            </button>
          )}

          {gating.currentStep < HOSPITAL_STEPS.length - 1 ? (
            <button
              onClick={handleNext}
              className="btn-primary flex-1 flex items-center justify-center gap-2"
            >
              Next <ArrowRight className="w-5 h-5" />
            </button>
          ) : (
            <button
              onClick={handleSubmit}
              disabled={submitting || loading}
              className="btn-primary flex-1"
            >
              {submitting || loading ? 'Submitting...' : 'Submit for Verification'}
            </button>
          )}
        </div>
      </div>
    </motion.div>
  );
};
