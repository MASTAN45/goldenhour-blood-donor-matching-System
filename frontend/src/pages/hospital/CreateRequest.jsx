/**
 * CreateRequest – 3-step stepper for hospital blood requests with pose-to-pose transitions
 * and squash-and-stretch drop picker buttons.
 */
import { useState, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { motion, AnimatePresence } from 'framer-motion';
import { ArrowLeft, ArrowRight, CheckCircle, AlertCircle, Minus, Plus } from 'lucide-react';
import { requests } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { formatBloodGroup } from '../../utils/bloodGroup';
import {
  getStepSlideVariants,
  getShakeKeyframes,
  useReducedMotionSafe,
  SPRINGS,
  DURATIONS,
} from '../../motion';

const BLOOD_GROUPS = [
  'A_POSITIVE',
  'A_NEGATIVE',
  'B_POSITIVE',
  'B_NEGATIVE',
  'AB_POSITIVE',
  'AB_NEGATIVE',
  'O_POSITIVE',
  'O_NEGATIVE',
];

const URGENCIES = [
  {
    value: 'CRITICAL',
    label: 'Critical',
    desc: 'Immediate need — life at risk',
    expiry: 'Expires in 6 hours',
    reach: 'Donors expected within 60 minutes',
    reachMinutes: 60,
    color: 'crimson',
  },
  {
    value: 'URGENT',
    label: 'Urgent',
    desc: 'Surgery or transfusion within the day',
    expiry: 'Expires in 24 hours',
    reach: 'Donors expected within 3 hours',
    reachMinutes: 180,
    color: 'gold',
  },
  {
    value: 'ROUTINE',
    label: 'Routine',
    desc: 'Planned procedure — flexible timing',
    expiry: 'Expires in 7 days',
    reach: 'No arrival deadline',
    reachMinutes: null,
    color: 'teal',
  },
];

const STEP_NAMES = ['Patient need', 'Contact details', 'Review'];

const StepDot = ({ index, current, done }) => (
  <div className={`flex items-center gap-2 ${index <= current ? 'text-white' : 'text-white/30'}`}>
    <div
      className={`w-8 h-8 rounded-full flex items-center justify-center text-sm font-bold transition-colors ${
        done ? 'bg-teal' : index === current ? 'bg-crimson' : 'bg-white/10'
      }`}
    >
      {done ? <CheckCircle className="w-5 h-5" /> : index + 1}
    </div>
    <span className="text-sm font-medium hidden sm:block">{STEP_NAMES[index]}</span>
  </div>
);

export const CreateRequest = () => {
  const [step, setStep] = useState(0);
  const [formData, setFormData] = useState({
    bloodGroup: '',
    units: 2,
    urgency: '',
    ward: '',
    contactPerson: '',
    contactPhone: '',
    notes: '',
  });
  const [errors, setErrors] = useState({});
  const [shakeCount, setShakeCount] = useState(0);
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();
  const toast = useToast();
  const prevStepRef = useRef(0);
  const reduced = useReducedMotionSafe();

  const direction = step >= prevStepRef.current ? 1 : -1;
  prevStepRef.current = step;
  const stepVariants = getStepSlideVariants(direction, reduced);

  const selectedUrgency = URGENCIES.find((u) => u.value === formData.urgency);

  const validateStep = (s) => {
    const errs = {};
    if (s === 0) {
      if (!formData.bloodGroup) errs.bloodGroup = 'Select a blood group';
      if (!formData.urgency) errs.urgency = 'Select an urgency level';
      if (!formData.units || formData.units < 1 || formData.units > 10) {
        errs.units = 'Enter a number between 1 and 10';
      }
    }
    if (s === 1) {
      if (!formData.contactPerson.trim()) errs.contactPerson = 'Enter the contact person name';
      if (!formData.contactPhone.trim()) errs.contactPhone = 'Enter the contact phone number';
    }
    return errs;
  };

  const handleNext = () => {
    const errs = validateStep(step);
    if (Object.keys(errs).length > 0) {
      setErrors(errs);
      setShakeCount((c) => c + 1);
      return;
    }
    setErrors({});
    setStep(step + 1);
  };

  const handleBack = () => {
    setErrors({});
    setStep(step - 1);
  };

  const handleSubmit = async () => {
    const e0 = validateStep(0);
    const e1 = validateStep(1);
    const allErrors = { ...e0, ...e1 };
    if (Object.keys(allErrors).length > 0) {
      setErrors(allErrors);
      setShakeCount((c) => c + 1);
      setStep(Object.keys(e0).length > 0 ? 0 : 1);
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        bloodGroup: formData.bloodGroup,
        units: formData.units,
        urgency: formData.urgency,
        patientName: formData.ward || 'Ward patient',
        notes:
          [
            formData.ward ? `Ward/Dept: ${formData.ward}` : '',
            formData.contactPerson ? `Contact: ${formData.contactPerson}` : '',
            formData.notes,
          ]
            .filter(Boolean)
            .join(' | ') || null,
        reachWithinMinutes: selectedUrgency?.reachMinutes || null,
      };

      const response = await requests.create(payload);
      toast('Blood request created. Matching donors are being alerted.', 'success', 'create-request');
      const newId = response?.id ?? response?.requestId ?? response?.summary?.id ?? null;
      if (newId) {
        navigate(`/hospital/requests/${newId}`);
      } else {
        navigate('/hospital/history');
      }
    } catch (err) {
      setShakeCount((c) => c + 1);
      if (err.status === 400 && err.details) {
        const mapped = {};
        const fieldMap = { bloodGroup: 'bloodGroup', units: 'units', urgency: 'urgency', patientName: 'contactPerson' };
        Object.entries(err.details).forEach(([k, v]) => {
          mapped[fieldMap[k] || k] = v;
        });
        setErrors(mapped);
        if (mapped.bloodGroup || mapped.urgency || mapped.units) setStep(0);
        else if (mapped.contactPerson || mapped.contactPhone) setStep(1);
      } else if (err.status === 403) {
        toast(err.message || 'Your hospital is not verified yet. Contact admin.', 'error', 'create-403');
      } else if (err.status === 0 || err.code === 'NETWORK_ERROR') {
        toast('Network error. Please check your connection and retry.', 'error', 'create-network');
      } else {
        toast(err.message || 'Request could not be created. Please try again.', 'error', 'create-error');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const hasErrors = Object.keys(errors).length > 0;

  return (
    <div className="max-w-2xl mx-auto space-y-6">
      <button onClick={() => navigate('/hospital')} className="flex items-center gap-2 text-white/60 hover:text-white transition-colors">
        <ArrowLeft className="w-5 h-5" />
        Back
      </button>

      <motion.div
        animate={shakeCount > 0 ? getShakeKeyframes(reduced) : { x: 0 }}
        className="glass p-8 rounded-4xl"
      >
        <h1 className="text-3xl font-bold mb-2">Create Blood Request</h1>
        <p className="text-white/60 text-sm mb-6">
          Units means donors needed — one whole-blood donation each.
        </p>

        {/* Smooth gliding progress bar (scaleX on origin-left) */}
        <div className="h-1.5 rounded-full bg-white/10 overflow-hidden mb-5">
          <motion.div
            className="w-full h-full bg-teal origin-left"
            style={{ transformOrigin: 'left' }}
            initial={false}
            animate={{ scaleX: (step + 1) / STEP_NAMES.length }}
            transition={reduced ? { duration: DURATIONS.reduced } : SPRINGS.snappy}
          />
        </div>

        {/* Step indicator */}
        <div className="flex items-center gap-2 mb-8">
          {STEP_NAMES.map((_, i) => (
            <div key={i} className="flex items-center gap-2 flex-1">
              <StepDot index={i} current={step} done={i < step} />
              {i < STEP_NAMES.length - 1 && (
                <div className={`flex-1 h-px transition-colors ${i < step ? 'bg-teal' : 'bg-white/10'}`} />
              )}
            </div>
          ))}
        </div>

        {hasErrors && (
          <div className="mb-6 p-4 rounded-2xl bg-crimson/10 border border-crimson/30">
            <div className="flex items-start gap-3">
              <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
              <div>
                <p className="text-sm font-medium text-crimson mb-1">
                  Please complete {Object.keys(errors).length} field{Object.keys(errors).length !== 1 ? 's' : ''} before continuing
                </p>
                <ul className="text-xs text-crimson/80 space-y-0.5">
                  {Object.values(errors).map((msg, i) => (
                    <li key={i}>• {msg}</li>
                  ))}
                </ul>
              </div>
            </div>
          </div>
        )}

        <AnimatePresence mode="wait">
          {step === 0 && (
            <motion.div
              key="step0"
              initial={stepVariants.initial}
              animate={stepVariants.animate}
              exit={stepVariants.exit}
              className="space-y-6"
            >
              <div>
                <label className="block text-sm font-medium mb-3">
                  Blood group needed <span className="text-crimson">*</span>
                </label>
                <div className="grid grid-cols-4 gap-3">
                  {BLOOD_GROUPS.map((bg) => (
                    <motion.button
                      key={bg}
                      type="button"
                      whileTap={reduced ? undefined : { scale: 0.94 }}
                      transition={SPRINGS.squash}
                      onClick={() => {
                        setFormData({ ...formData, bloodGroup: bg });
                        setErrors({ ...errors, bloodGroup: undefined });
                      }}
                      className={`p-4 rounded-2xl font-bold transition-colors ${
                        formData.bloodGroup === bg
                          ? 'bg-crimson text-white ring-2 ring-crimson'
                          : 'glass hover:bg-white/10'
                      }`}
                    >
                      {formatBloodGroup(bg)}
                    </motion.button>
                  ))}
                </div>
                {errors.bloodGroup && (
                  <p className="text-xs text-crimson mt-2 flex items-center gap-1">
                    <AlertCircle className="w-3 h-3" /> {errors.bloodGroup}
                  </p>
                )}
              </div>

              <div>
                <label className="block text-sm font-medium mb-2">
                  Donors needed <span className="text-crimson">*</span>
                </label>
                <p className="text-xs text-white/50 mb-3">
                  Each donor gives one whole-blood donation. Request up to 10 donors.
                </p>
                <div className="flex items-center gap-4">
                  <button
                    type="button"
                    onClick={() => setFormData({ ...formData, units: Math.max(1, formData.units - 1) })}
                    disabled={formData.units <= 1}
                    className="w-12 h-12 rounded-2xl glass flex items-center justify-center disabled:opacity-30 hover:bg-white/10 transition-colors"
                    aria-label="Decrease"
                  >
                    <Minus className="w-5 h-5" />
                  </button>
                  <span className="text-4xl font-bold w-16 text-center">{formData.units}</span>
                  <button
                    type="button"
                    onClick={() => setFormData({ ...formData, units: Math.min(10, formData.units + 1) })}
                    disabled={formData.units >= 10}
                    className="w-12 h-12 rounded-2xl glass flex items-center justify-center disabled:opacity-30 hover:bg-white/10 transition-colors"
                    aria-label="Increase"
                  >
                    <Plus className="w-5 h-5" />
                  </button>
                  <span className="text-white/60 text-sm">donor{formData.units !== 1 ? 's' : ''} needed</span>
                </div>
                {errors.units && (
                  <p className="text-xs text-crimson mt-2 flex items-center gap-1">
                    <AlertCircle className="w-3 h-3" /> {errors.units}
                  </p>
                )}
              </div>

              <div>
                <label className="block text-sm font-medium mb-3">
                  Urgency <span className="text-crimson">*</span>
                </label>
                <div className="space-y-3">
                  {URGENCIES.map((u) => (
                    <button
                      key={u.value}
                      type="button"
                      onClick={() => {
                        setFormData({ ...formData, urgency: u.value });
                        setErrors({ ...errors, urgency: undefined });
                      }}
                      className={`w-full p-4 rounded-2xl text-left transition-colors ${
                        formData.urgency === u.value
                          ? `bg-${u.color}/20 border-2 border-${u.color}`
                          : 'glass hover:bg-white/10 border-2 border-transparent'
                      }`}
                    >
                      <div className={`font-bold ${formData.urgency === u.value ? `text-${u.color}` : ''}`}>
                        {u.label}
                      </div>
                      <div className="text-sm text-white/70 mt-0.5">{u.desc}</div>
                      <div className="text-xs text-white/50 mt-1">
                        {u.expiry} · {u.reach}
                      </div>
                    </button>
                  ))}
                </div>
                {errors.urgency && (
                  <p className="text-xs text-crimson mt-2 flex items-center gap-1">
                    <AlertCircle className="w-3 h-3" /> {errors.urgency}
                  </p>
                )}
              </div>
            </motion.div>
          )}

          {step === 1 && (
            <motion.div
              key="step1"
              initial={stepVariants.initial}
              animate={stepVariants.animate}
              exit={stepVariants.exit}
              className="space-y-5"
            >
              <div className="glass p-4 rounded-2xl bg-teal/5 border border-teal/20">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="text-xs text-white/50">Patient need</p>
                    <p className="font-bold">
                      {formData.bloodGroup ? formatBloodGroup(formData.bloodGroup) : '—'} · {formData.units} donor
                      {formData.units !== 1 ? 's' : ''} · {formData.urgency || '—'}
                    </p>
                  </div>
                  <button onClick={() => setStep(0)} className="text-xs text-white/50 hover:text-white">
                    Edit
                  </button>
                </div>
              </div>

              <div>
                <label htmlFor="ward" className="block text-sm font-medium mb-2">
                  Ward or department <span className="text-white/40">(optional)</span>
                </label>
                <input
                  id="ward"
                  type="text"
                  value={formData.ward}
                  onChange={(e) => setFormData({ ...formData, ward: e.target.value })}
                  className="w-full glass px-4 py-3 rounded-2xl"
                  placeholder="e.g., ICU, Surgery ward 3"
                />
              </div>

              <div>
                <label htmlFor="contactPerson" className="block text-sm font-medium mb-2">
                  Contact person <span className="text-crimson">*</span>
                </label>
                <input
                  id="contactPerson"
                  type="text"
                  value={formData.contactPerson}
                  onChange={(e) => {
                    setFormData({ ...formData, contactPerson: e.target.value });
                    setErrors({ ...errors, contactPerson: undefined });
                  }}
                  className={`w-full glass px-4 py-3 rounded-2xl ${errors.contactPerson ? 'border border-crimson/50' : ''}`}
                  placeholder="Name of staff to contact"
                  required
                  aria-required
                />
                {errors.contactPerson && (
                  <p className="text-xs text-crimson mt-1 flex items-center gap-1">
                    <AlertCircle className="w-3 h-3" /> {errors.contactPerson}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="contactPhone" className="block text-sm font-medium mb-2">
                  Contact phone <span className="text-crimson">*</span>
                </label>
                <input
                  id="contactPhone"
                  type="tel"
                  value={formData.contactPhone}
                  onChange={(e) => {
                    setFormData({ ...formData, contactPhone: e.target.value });
                    setErrors({ ...errors, contactPhone: undefined });
                  }}
                  className={`w-full glass px-4 py-3 rounded-2xl ${errors.contactPhone ? 'border border-crimson/50' : ''}`}
                  placeholder="+91 98765 43210"
                  required
                  aria-required
                />
                <p className="text-xs text-white/40 mt-1">
                  Shown to the donor only after they accept. Not included in emails.
                </p>
                {errors.contactPhone && (
                  <p className="text-xs text-crimson mt-1 flex items-center gap-1">
                    <AlertCircle className="w-3 h-3" /> {errors.contactPhone}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="notes" className="block text-sm font-medium mb-2">
                  Additional notes <span className="text-white/40">(optional)</span>
                </label>
                <textarea
                  id="notes"
                  value={formData.notes}
                  onChange={(e) => setFormData({ ...formData, notes: e.target.value })}
                  className="w-full glass px-4 py-3 rounded-2xl h-24 resize-none"
                  placeholder="Instructions for arriving donors. Do not include patient name or identifying details."
                  maxLength={500}
                />
                <p className="text-xs text-white/40 mt-1">
                  Do not include patient name, diagnosis, or phone numbers in notes.
                </p>
              </div>
            </motion.div>
          )}

          {step === 2 && (
            <motion.div
              key="step2"
              initial={stepVariants.initial}
              animate={stepVariants.animate}
              exit={stepVariants.exit}
              className="space-y-4"
            >
              <h2 className="text-xl font-bold mb-4">Review before submitting</h2>

              <div className="glass p-5 rounded-3xl space-y-4">
                <div className="flex justify-between items-center">
                  <span className="text-white/60 text-sm">Blood group</span>
                  <span className="font-bold text-lg">{formData.bloodGroup ? formatBloodGroup(formData.bloodGroup) : '—'}</span>
                </div>
                <div className="flex justify-between items-center">
                  <span className="text-white/60 text-sm">Donors needed</span>
                  <span className="font-bold">{formData.units}</span>
                </div>
                <div className="flex justify-between items-center">
                  <span className="text-white/60 text-sm">Urgency</span>
                  <span className="font-bold">{formData.urgency || '—'}</span>
                </div>
                {selectedUrgency && (
                  <>
                    <div className="flex justify-between items-center">
                      <span className="text-white/60 text-sm">Expiry</span>
                      <span className="text-sm">{selectedUrgency.expiry}</span>
                    </div>
                    <div className="flex justify-between items-center">
                      <span className="text-white/60 text-sm">Arrival window</span>
                      <span className="text-sm">{selectedUrgency.reach}</span>
                    </div>
                  </>
                )}
                <div className="border-t border-white/10 pt-4">
                  <div className="flex justify-between items-center">
                    <span className="text-white/60 text-sm">Contact person</span>
                    <span className="text-sm">{formData.contactPerson || '—'}</span>
                  </div>
                  <div className="flex justify-between items-center mt-2">
                    <span className="text-white/60 text-sm">Contact phone</span>
                    <span className="text-sm">{formData.contactPhone || '—'}</span>
                  </div>
                  {formData.ward && (
                    <div className="flex justify-between items-center mt-2">
                      <span className="text-white/60 text-sm">Ward / dept</span>
                      <span className="text-sm">{formData.ward}</span>
                    </div>
                  )}
                  {formData.notes && (
                    <div className="mt-3">
                      <span className="text-white/60 text-sm block mb-1">Notes</span>
                      <p className="text-sm text-white/80 bg-white/5 p-3 rounded-xl">{formData.notes}</p>
                    </div>
                  )}
                </div>
              </div>

              <div className="glass p-4 rounded-2xl bg-gold/5 border border-gold/20">
                <p className="text-xs text-white/70">
                  Once submitted, matching donors will be alerted immediately. The contact phone is shared only after a
                  donor accepts — it does not appear in notification emails.
                </p>
              </div>
            </motion.div>
          )}
        </AnimatePresence>

        <div className="mt-8 flex gap-3">
          {step > 0 && (
            <button onClick={handleBack} className="btn-secondary flex-1">
              Back
            </button>
          )}
          {step < 2 ? (
            <button onClick={handleNext} className="btn-primary flex-1 flex items-center justify-center gap-2">
              Next <ArrowRight className="w-5 h-5" />
            </button>
          ) : (
            <button
              onClick={handleSubmit}
              disabled={submitting}
              className="btn-primary flex-1 disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {submitting ? 'Submitting...' : 'Create Request'}
            </button>
          )}
        </div>
      </motion.div>
    </div>
  );
};
