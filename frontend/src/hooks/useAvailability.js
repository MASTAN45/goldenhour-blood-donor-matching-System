import { useState, useEffect, useRef } from 'react';
import { apiClient } from '../lib/api';

export const useAvailability = () => {
  const [checking, setChecking] = useState({});
  const [available, setAvailable] = useState({});
  const [taken, setTaken] = useState({});
  const abortRef = useRef({});
  const timerRef = useRef({});

  const checkAvailability = (fields) => {
    Object.keys(fields).forEach(key => {
      if (timerRef.current[key]) clearTimeout(timerRef.current[key]);
      if (abortRef.current[key]) abortRef.current[key].abort();
      
      timerRef.current[key] = setTimeout(async () => {
        setChecking(prev => ({ ...prev, [key]: true }));
        setAvailable(prev => ({ ...prev, [key]: false }));
        setTaken(prev => ({ ...prev, [key]: false }));
        
        const controller = new AbortController();
        abortRef.current[key] = controller;
        
        try {
          const params = new URLSearchParams();
          Object.entries(fields).forEach(([k, v]) => {
            if (v) params.append(k, v);
          });
          
          const result = await apiClient(`/auth/availability?${params}`, {
            signal: controller.signal
          });
          
          const fieldMap = {
            email: 'emailTaken',
            phone: 'phoneTaken',
            registrationNo: 'registrationNoTaken',
            hospitalName: 'hospitalNameTaken'
          };
          
          const isTaken = result[fieldMap[key]];
          setAvailable(prev => ({ ...prev, [key]: !isTaken }));
          setTaken(prev => ({ ...prev, [key]: isTaken }));
        } catch (err) {
          if (err.name !== 'AbortError' && err.status !== 429) {
            setAvailable(prev => ({ ...prev, [key]: true }));
          }
        } finally {
          setChecking(prev => ({ ...prev, [key]: false }));
        }
      }, 500);
    });
  };

  useEffect(() => {
    return () => {
      Object.values(timerRef.current).forEach(clearTimeout);
      Object.values(abortRef.current).forEach(c => c.abort());
    };
  }, []);

  return { checking, available, taken, checkAvailability };
};