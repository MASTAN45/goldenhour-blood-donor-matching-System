/**
 * Step indicator component with controlled navigation.
 * Implements PROMPT 3 A0: can go back freely, cannot skip ahead.
 */

import { Check } from 'lucide-react';
import { motion } from 'framer-motion';
import { SPRINGS, DURATIONS, useReducedMotionSafe } from '../../motion';

export const StepIndicator = ({
  steps,
  currentStep,
  maxReachedStep,
  onStepClick,
  className = ''
}) => {
  const reduced = useReducedMotionSafe();
  const progressRatio = Math.max(0.05, Math.min(1, (currentStep + 1) / Math.max(1, steps.length)));

  return (
    <div className={`mb-6 ${className}`}>
      {/* Gliding step bar (GPU transform: scaleX on origin-left) */}
      <div className="h-1.5 w-full rounded-full bg-white/10 overflow-hidden mb-3">
        <motion.div
          className="h-full w-full bg-gold origin-left"
          style={{ transformOrigin: 'left' }}
          initial={false}
          animate={{ scaleX: progressRatio }}
          transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
        />
      </div>

      {/* Step click controls */}
      <div className="flex gap-2 mb-3">
        {steps.map((_, index) => (
          <button
            key={index}
            onClick={() => onStepClick(index)}
            disabled={index > maxReachedStep}
            className={`
              h-2 flex-1 rounded-full transition-colors duration-150
              ${index <= currentStep ? 'bg-gold' : 'bg-white/20'}
              ${index <= maxReachedStep ? 'cursor-pointer hover:opacity-80' : 'cursor-not-allowed'}
            `}
            aria-label={`Step ${index + 1}${index <= maxReachedStep ? ', clickable' : ', locked'}`}
          />
        ))}
      </div>

      {/* Step labels */}
      <div className="flex justify-between items-center">
        <p className="text-sm text-white/60">
          Step {currentStep + 1} of {steps.length}
        </p>
        
        {/* Optional: Show step names */}
        {steps[currentStep].name && (
          <p className="text-sm font-medium">
            {steps[currentStep].name}
          </p>
        )}
      </div>

      {/* Detailed step list (optional, for complex wizards) */}
      {steps.length > 4 && (
        <div className="mt-4 grid grid-cols-2 md:grid-cols-4 gap-2">
          {steps.map((step, index) => (
            <button
              key={index}
              onClick={() => onStepClick(index)}
              disabled={index > maxReachedStep}
              className={`
                p-2 rounded-xl text-xs text-left transition-all
                ${index === currentStep ? 'bg-gold/20 text-gold' : 'glass text-white/60'}
                ${index < currentStep ? 'text-green-500' : ''}
                ${index <= maxReachedStep ? 'cursor-pointer hover:bg-white/10' : 'cursor-not-allowed opacity-50'}
              `}
            >
              <div className="flex items-center gap-2">
                {index < currentStep && (
                  <Check className="w-4 h-4" />
                )}
                <span className="font-medium">{index + 1}.</span>
                <span className="truncate">{step.name || `Step ${index + 1}`}</span>
              </div>
            </button>
          ))}
        </div>
      )}
    </div>
  );
};
