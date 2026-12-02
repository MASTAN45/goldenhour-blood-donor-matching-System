/**
 * Shared wizard gating hook implementing A0 requirements.
 * Handles step validation, navigation control, and duplicate checks.
 */

import { useState, useRef, useEffect } from 'react';
import { validateStep, countCompletedFields } from '../lib/formValidation';

export const useWizardGating = (steps, formData, isDonor = true, allowedDomains = 'gmail.com') => {
  const [currentStep, setCurrentStep] = useState(0);
  const [touchedSteps, setTouchedSteps] = useState(new Set());
  const [stepErrors, setStepErrors] = useState({});
  const [focusField, setFocusField] = useState(null);
  const [showShake, setShowShake] = useState(false);
  const [pendingDuplicateChecks, setPendingDuplicateChecks] = useState({});

  // Track the highest step user has reached
  const [maxReachedStep, setMaxReachedStep] = useState(0);

  const summaryRef = useRef(null);

  /**
   * Validate current step before allowing navigation
   */
  const validateCurrentStep = (checking = {}) => {
    const stepConfig = steps[currentStep];
    if (!stepConfig || !stepConfig.required) {
      return { valid: true, errors: {}, summary: '', firstErrorField: null };
    }

    const validation = validateStep(stepConfig.required, formData, isDonor, allowedDomains);

    // Check if any duplicate checks are still pending
    const hasPendingChecks = stepConfig.required.some(field => 
      ['email', 'phone', 'registrationNo', 'hospitalName'].includes(field) && checking[field]
    );

    if (hasPendingChecks) {
      return { 
        valid: false, 
        errors: {}, 
        summary: 'Checking availability...', 
        firstErrorField: null,
        pending: true 
      };
    }

    return { ...validation, valid: validation.errorCount === 0 };
  };

  /**
   * Handle Next button click with comprehensive gating
   */
  const handleNext = (takenFields = {}, checking = {}) => {
    // Add taken field errors
    const validation = validateCurrentStep(checking);
    
    // Merge server-side "taken" errors
    const combinedErrors = { ...validation.errors };
    Object.keys(takenFields).forEach(field => {
      if (takenFields[field]) {
        if (field === 'email') {
          combinedErrors.email = 'This email is already registered';
        } else if (field === 'phone') {
          combinedErrors.phone = 'This mobile number is already registered';
        } else if (field === 'registrationNo') {
          combinedErrors.registrationNo = 'This registration number is already taken';
        } else if (field === 'hospitalName') {
          combinedErrors.hospitalName = 'A hospital with this name already exists in this city';
        }
      }
    });

    const errorCount = Object.keys(combinedErrors).length;
    const hasErrors = errorCount > 0 || validation.pending;

    if (hasErrors) {
      // Mark step as touched
      setTouchedSteps(prev => new Set([...prev, currentStep]));
      
      // Set errors for display
      setStepErrors(prev => ({ ...prev, [currentStep]: combinedErrors }));
      
      // Determine first error field
      const firstErrorField = Object.keys(combinedErrors)[0] || validation.firstErrorField;
      
      // Set focus target
      if (firstErrorField) {
        setFocusField(firstErrorField);
        // Clear focus after a tick to allow re-triggering
        setTimeout(() => setFocusField(null), 100);
      }

      // Trigger shake animation
      setShowShake(true);
      setTimeout(() => setShowShake(false), 500);

      // Scroll summary into view
      if (summaryRef.current) {
        summaryRef.current.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      }

      return false;
    }

    // Clear errors for this step
    setStepErrors(prev => {
      const updated = { ...prev };
      delete updated[currentStep];
      return updated;
    });

    // Advance to next step
    const nextStep = currentStep + 1;
    setCurrentStep(nextStep);
    setMaxReachedStep(Math.max(maxReachedStep, nextStep));
    
    return true;
  };

  /**
   * Handle Back button - always allowed
   */
  const handleBack = () => {
    if (currentStep > 0) {
      setCurrentStep(currentStep - 1);
      // Clear errors for previous step when going back
      setStepErrors(prev => {
        const updated = { ...prev };
        delete updated[currentStep - 1];
        return updated;
      });
    }
  };

  /**
   * Handle step indicator click - can go back freely, but not skip ahead
   */
  const handleStepClick = (targetStep) => {
    if (targetStep <= maxReachedStep && targetStep !== currentStep) {
      setCurrentStep(targetStep);
    }
  };

  /**
   * Get progress info for current step
   */
  const getStepProgress = () => {
    const stepConfig = steps[currentStep];
    if (!stepConfig || !stepConfig.required) {
      return null;
    }

    const { completed, total } = countCompletedFields(
      stepConfig.required, 
      formData, 
      isDonor, 
      allowedDomains
    );

    return { completed, total };
  };

  /**
   * Get current step's errors
   */
  const getCurrentStepErrors = () => {
    return stepErrors[currentStep] || {};
  };

  /**
   * Check if step has been touched
   */
  const isStepTouched = (step) => {
    return touchedSteps.has(step);
  };

  /**
   * Mark field as touched
   */
  const touchField = (field) => {
    setTouchedSteps(prev => new Set([...prev, currentStep]));
  };

  /**
   * Clear error for a specific field
   */
  const clearFieldError = (field) => {
    setStepErrors(prev => {
      const stepErrs = { ...prev[currentStep] };
      delete stepErrs[field];
      return { ...prev, [currentStep]: stepErrs };
    });
  };

  /**
   * Validate all steps before final submit
   */
  const validateAllSteps = () => {
    const allErrors = {};
    let firstFailingStep = null;
    let firstFailingField = null;

    steps.forEach((stepConfig, stepIndex) => {
      if (stepConfig.required && stepConfig.required.length > 0) {
        const validation = validateStep(stepConfig.required, formData, isDonor, allowedDomains);
        if (validation.errorCount > 0) {
          allErrors[stepIndex] = validation.errors;
          if (firstFailingStep === null) {
            firstFailingStep = stepIndex;
            firstFailingField = validation.firstErrorField;
          }
        }
      }
    });

    if (firstFailingStep !== null) {
      setStepErrors(allErrors);
      setCurrentStep(firstFailingStep);
      setFocusField(firstFailingField);
      setTimeout(() => setFocusField(null), 100);
      return { valid: false, step: firstFailingStep, field: firstFailingField };
    }

    return { valid: true };
  };

  /**
   * Handle server validation errors (400/409)
   */
  const handleServerErrors = (serverErrors) => {
    // serverErrors format: { field: message }
    // Map errors to their steps and display them
    const errorsByStep = {};
    let firstFailingStep = null;
    let firstFailingField = null;

    Object.entries(serverErrors).forEach(([field, message]) => {
      // Find which step contains this field
      const stepIndex = steps.findIndex(step => 
        step.required && step.required.includes(field)
      );

      if (stepIndex >= 0) {
        if (!errorsByStep[stepIndex]) {
          errorsByStep[stepIndex] = {};
        }
        errorsByStep[stepIndex][field] = message;

        if (firstFailingStep === null) {
          firstFailingStep = stepIndex;
          firstFailingField = field;
        }
      }
    });

    if (firstFailingStep !== null) {
      setStepErrors(errorsByStep);
      setCurrentStep(firstFailingStep);
      setFocusField(firstFailingField);
      setTimeout(() => setFocusField(null), 100);
    }
  };

  return {
    currentStep,
    setCurrentStep,
    maxReachedStep,
    handleNext,
    handleBack,
    handleStepClick,
    getStepProgress,
    getCurrentStepErrors,
    isStepTouched,
    touchField,
    clearFieldError,
    validateAllSteps,
    handleServerErrors,
    focusField,
    showShake,
    summaryRef,
    validateCurrentStep
  };
};
