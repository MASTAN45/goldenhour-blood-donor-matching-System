import { useState, useEffect } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import { ArrowLeft, Heart, Building2, AlertCircle } from 'lucide-react';
import { useRegister } from '../hooks/useRegister';
import { useToast } from '../components/Toast';
import { AuroraBackground } from '../components/AuroraBackground';
import { LocationPicker } from '../components/LocationPicker';
import { DonorWizardNew } from '../components/register/DonorWizardNew';
import { HospitalWizardNew } from '../components/register/HospitalWizardNew';
import { MagneticCta, useReducedMotionSafe, DURATIONS, EASINGS } from '../motion';

const isInIndia = (lat, lng) => lat >= 5 && lat <= 40 && lng >= 65 && lng <= 100;

export const Register = () => {
  const [choice, setChoice] = useState(null);
  const [formData, setFormData] = useState({
    // Common
    email: '', password: '', phone: '',
    // Donor
    fullName: '', dateOfBirth: '', gender: 'MALE',
    weightKg: 50, bloodGroup: 'O_POSITIVE', healthDeclarationOk: null, lastDonationDate: null,
    neverDonated: true, latitude: null, longitude: null, privacyConsentAccepted: false,
    // Hospital
    hospitalName: '', type: '', registrationNo: '', is24x7: false,
    address: '', city: '', state: '', pincode: '', bloodBankPhone: '', emergencyContact: ''
  });
  const [showLocationPicker, setShowLocationPicker] = useState(false);
  const [pendingSubmit, setPendingSubmit] = useState(false);
  const navigate = useNavigate();
  const toast = useToast();
  const { registerDonor, registerHospital, loading, error, fieldErrors } = useRegister();

  // Listen for location picker events
  useEffect(() => {
    const handleOpenLocationPicker = () => setShowLocationPicker(true);
    window.addEventListener('openLocationPicker', handleOpenLocationPicker);
    return () => window.removeEventListener('openLocationPicker', handleOpenLocationPicker);
  }, []);

  const handleDonorSubmit = async () => {
    if (!formData.latitude || !formData.longitude) {
      setShowLocationPicker(true);
      setPendingSubmit(true);
      return;
    }
    if (!isInIndia(formData.latitude, formData.longitude)) {
      toast('Location must be within India', 'error');
      return;
    }
    try {
      await registerDonor(formData);
      toast('Registration complete. When a hospital posts a request matching your blood group, you will receive an alert here and by email.', 'success');
      navigate('/donor');
    } catch (err) {}
  };

  const handleHospitalSubmit = async () => {
    if (!formData.latitude || !formData.longitude) {
      toast('Please select your hospital location', 'error');
      return;
    }
    if (!isInIndia(formData.latitude, formData.longitude)) {
      toast('Location must be within India', 'error');
      return;
    }
    try {
      await registerHospital(formData);
      toast('Hospital registered! Awaiting admin verification.', 'success');
      navigate('/hospital');
    } catch (err) {}
  };

  const handleLocationSelect = (lat, lng) => {
    setFormData({ ...formData, latitude: lat, longitude: lng });
    setShowLocationPicker(false);
    if (pendingSubmit && choice === 'donor') {
      setPendingSubmit(false);
      setTimeout(() => handleDonorSubmit(), 100);
    }
  };

  if (showLocationPicker) {
    return (
      <div className="min-h-screen flex items-center justify-center p-4">
        <AuroraBackground />
        <LocationPicker
          initialLat={formData.latitude}
          initialLng={formData.longitude}
          onSelect={handleLocationSelect}
          onCancel={() => {
            setShowLocationPicker(false);
            setPendingSubmit(false);
          }}
        />
      </div>
    );
  }

  if (!choice) {
    return (
      <div className="min-h-screen flex items-center justify-center p-4">
        <AuroraBackground />
        <div className="max-w-4xl w-full">
          <motion.div initial={{ opacity: 0, y: -12 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: DURATIONS.base, ease: EASINGS.standard }}
            className="text-center mb-8"
          >
            <h1 className="text-5xl font-bold mb-4">Join GoldenHour</h1>
            <p className="text-xl text-white/60">Choose how you want to help save lives</p>
          </motion.div>

          <div className="grid md:grid-cols-2 gap-6">
            <MagneticCta
              type="button"
              onClick={() => setChoice('donor')}
              className="glass p-8 rounded-4xl text-left hover:bg-white/10 transition-colors group"
            >
              <Heart className="w-12 h-12 text-crimson mb-4 group-hover:scale-110 transition-transform" />
              <h2 className="text-2xl font-bold mb-2">Register as Donor</h2>
              <p className="text-white/60">Share your blood, save lives in emergencies</p>
            </MagneticCta>

            <MagneticCta
              type="button"
              onClick={() => setChoice('hospital')}
              className="glass p-8 rounded-4xl text-left hover:bg-white/10 transition-colors group"
            >
              <Building2 className="w-12 h-12 text-gold mb-4 group-hover:scale-110 transition-transform" />
              <h2 className="text-2xl font-bold mb-2">Register as Hospital</h2>
              <p className="text-white/60">Request blood for patients in need</p>
            </MagneticCta>
          </div>

          <div className="text-center mt-8">
            <Link to="/login" className="text-white/60 hover:text-white text-sm">
              Already have an account? <span className="text-gold">Sign in</span>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex items-center justify-center p-4">
      <AuroraBackground />
      <div className="max-w-2xl w-full">
        <div className="mb-6">
          <button onClick={() => setChoice(null)} className="flex items-center gap-2 text-white/60 hover:text-white">
            <ArrowLeft className="w-5 h-5" />
            Back
          </button>
        </div>

        <div className="glass p-8 rounded-4xl">
          {error && (
            <div className="mb-4 p-4 rounded-2xl bg-crimson/10 border border-crimson/30 flex items-start gap-3">
              <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
              <p className="text-sm text-crimson">{error}</p>
            </div>
          )}

          {choice === 'donor' ? (
            <DonorWizardNew
              formData={formData}
              setFormData={setFormData}
              onSubmit={handleDonorSubmit}
              loading={loading}
              serverError={error}
            />
          ) : (
            <HospitalWizardNew
              formData={formData}
              setFormData={setFormData}
              onSubmit={handleHospitalSubmit}
              loading={loading}
              serverError={error}
            />
          )}
        </div>
      </div>

      {showLocationPicker && (
        <div className="fixed inset-0 bg-midnight/80 backdrop-blur-md z-50 flex items-center justify-center p-4">
          <LocationPicker
            initialLat={formData.latitude}
            initialLng={formData.longitude}
            onSelect={(lat, lng, address) => {
              setFormData(prev => ({
                ...prev,
                latitude: lat,
                longitude: lng,
                ...(address ? { city: address.split(',')[0].trim() } : {})
              }));
              setShowLocationPicker(false);
              toast('Location selected', 'success');
              if (pendingSubmit) {
                setPendingSubmit(false);
              }
            }}
            onCancel={() => {
              setShowLocationPicker(false);
              setPendingSubmit(false);
            }}
          />
        </div>
      )}
    </div>
  );
};