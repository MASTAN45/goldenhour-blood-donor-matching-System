import { useState } from 'react';
import { Building2, Phone, MapPin, ExternalLink, Check, X } from 'lucide-react';
import { admin } from '../../lib/api';
import { useToast } from '../Toast';
import { RejectDialog } from './RejectDialog';

export const HospitalCard = ({ hospital, onUpdate }) => {
  const [loading, setLoading] = useState(false);
  const [showReject, setShowReject] = useState(false);
  const toast = useToast();

  const handleVerify = async () => {
    setLoading(true);
    try {
      await admin.verifyHospital(hospital.id);
      toast('Hospital verified successfully', 'success');
      onUpdate();
    } catch (err) {
      toast(err.message || 'Failed to verify hospital', 'error');
    } finally {
      setLoading(false);
    }
  };

  const handleReject = async (reason) => {
    setLoading(true);
    try {
      await admin.rejectHospital(hospital.id, reason);
      toast('Hospital rejected', 'success');
      setShowReject(false);
      onUpdate();
    } catch (err) {
      toast(err.message || 'Failed to reject hospital', 'error');
    } finally {
      setLoading(false);
    }
  };

  return (
    <>
      <div className="glass p-6 rounded-3xl">
        <div className="flex items-start justify-between mb-4">
          <div className="flex-1">
            <div className="flex items-center gap-3 mb-2">
              <Building2 className="w-6 h-6 text-teal" />
              <h3 className="text-xl font-bold">{hospital.name}</h3>
            </div>
            <p className="text-sm text-white/60 mb-4">Reg: {hospital.registrationNo}</p>
            
            <div className="grid md:grid-cols-2 gap-4 mb-4">
              <div>
                <p className="text-sm text-white/60">Email</p>
                <p className="font-semibold">{hospital.email}</p>
              </div>
              <div>
                <p className="text-sm text-white/60">Phone</p>
                <a href={`tel:${hospital.phone}`} className="font-semibold hover:text-gold">
                  {hospital.phone}
                </a>
              </div>
              <div className="md:col-span-2">
                <p className="text-sm text-white/60">Address</p>
                <p className="font-semibold">
                  {hospital.address}, {hospital.city}
                  {hospital.state ? `, ${hospital.state}` : ''}
                </p>
              </div>
            </div>

            {hospital.latitude && hospital.longitude && (
              <div className="flex items-center gap-2 text-sm text-white/60 mb-4">
                <MapPin className="w-4 h-4" />
                <span>{hospital.latitude.toFixed(4)}, {hospital.longitude.toFixed(4)}</span>
                <a
                  href={`https://www.google.com/maps?q=${hospital.latitude},${hospital.longitude}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="flex items-center gap-1 text-gold hover:underline"
                >
                  Open in Google Maps
                  <ExternalLink className="w-3 h-3" />
                </a>
              </div>
            )}

            {hospital.status === 'REJECTED' && hospital.rejectionReason && (
              <div className="p-3 rounded-2xl bg-crimson/10 border border-crimson/30">
                <p className="text-sm text-crimson">
                  <strong>Rejection Reason:</strong> {hospital.rejectionReason}
                </p>
              </div>
            )}
          </div>

          {hospital.status === 'PENDING' && (
            <div className="flex gap-2">
              <button
                onClick={handleVerify}
                disabled={loading}
                className="btn-primary flex items-center gap-2"
              >
                <Check className="w-4 h-4" />
                Approve
              </button>
              <button
                onClick={() => setShowReject(true)}
                disabled={loading}
                className="btn-secondary text-crimson flex items-center gap-2"
              >
                <X className="w-4 h-4" />
                Reject
              </button>
            </div>
          )}
        </div>
      </div>

      {showReject && (
        <RejectDialog
          hospitalName={hospital.name}
          onConfirm={handleReject}
          onCancel={() => setShowReject(false)}
          loading={loading}
        />
      )}
    </>
  );
};