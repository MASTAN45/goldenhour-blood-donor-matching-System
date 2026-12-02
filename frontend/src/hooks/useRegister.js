import { useState } from 'react';
import { auth, setTokens, donor } from '../lib/api';

export const useRegister = () => {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});

  const registerDonor = async (formData) => {
    setError(null);
    setFieldErrors({});
    setLoading(true);
    try {
      const payload = {
        email: formData.email,
        password: formData.password,
        phone: formData.phone,
        fullName: formData.fullName,
        dateOfBirth: formData.dateOfBirth,
        gender: formData.gender,
        bloodGroup: formData.bloodGroup,
        weightKg: formData.weightKg,
        healthDeclarationOk: formData.healthDeclarationOk,
        lastDonationDate: formData.neverDonated ? null : formData.lastDonationDate,
        privacyPolicyVersion: '2026-11-v1',
        privacyConsentAccepted: Boolean(formData.privacyConsentAccepted),
        healthConsentAccepted: Boolean(formData.healthDeclarationOk && formData.privacyConsentAccepted),
        locationConsentAccepted: Boolean(formData.latitude && formData.longitude && formData.privacyConsentAccepted)
      };
      const data = await auth.registerDonor(payload);
      setTokens(data.accessToken, data.refreshToken);
      localStorage.setItem('user', JSON.stringify({ 
        email: data.email, role: data.role, userId: data.userId 
      }));
      if (formData.latitude && formData.longitude) {
        try {
          await donor.updateLocation(formData.latitude, formData.longitude);
        } catch (e) {}
      }
      return data;
    } catch (err) {
      if (err.status === 400 && err.details) {
        setFieldErrors(err.details);
        setError('Please fix the errors below');
      } else {
        setError(err.message || 'Registration failed');
      }
      throw err;
    } finally {
      setLoading(false);
    }
  };

  const registerHospital = async (formData) => {
    setError(null);
    setFieldErrors({});
    setLoading(true);
    try {
      const data = await auth.registerHospital({
        email: formData.email,
        password: formData.password,
        phone: formData.phone,
        name: formData.hospitalName,
        type: formData.type,
        registrationNo: formData.registrationNo,
        is24x7: formData.is24x7 || false,
        address: formData.address,
        city: formData.city,
        state: formData.state || null,
        postalCode: formData.pincode,
        latitude: formData.latitude,
        longitude: formData.longitude,
        bloodBankPhone: formData.bloodBankPhone || null,
        emergencyContact: formData.emergencyContact || null
      });
      setTokens(data.accessToken, data.refreshToken);
      localStorage.setItem('user', JSON.stringify({ 
        email: data.email, role: data.role, userId: data.userId 
      }));
      return data;
    } catch (err) {
      if (err.status === 400 && err.details) {
        setFieldErrors(err.details);
        setError('Please fix the errors below');
      } else {
        setError(err.message || 'Registration failed');
      }
      throw err;
    } finally {
      setLoading(false);
    }
  };

  return { registerDonor, registerHospital, loading, error, fieldErrors };
};