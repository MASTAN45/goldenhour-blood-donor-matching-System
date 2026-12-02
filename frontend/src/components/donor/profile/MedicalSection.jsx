import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertCircle, CheckCircle } from 'lucide-react';
import { donor } from '../../../lib/api';
import { useToast } from '../../Toast';

export const MedicalSection = () => {
  const [editingHealth, setEditingHealth] = useState(false);
  const [editingDonation, setEditingDonation] = useState(false);
  const [lastDonationDate, setLastDonationDate] = useState('');
  const queryClient = useQueryClient();
  const toast = useToast();

  const { data: profile } = useQuery({
    queryKey: ['donor-profile'],
    queryFn: () => donor.getProfile()
  });

  const healthMutation = useMutation({
    mutationFn: (accepted) => donor.updateHealthDeclaration(accepted),
    onSuccess: () => {
      queryClient.invalidateQueries(['donor-profile']);
      queryClient.invalidateQueries(['donor-me']);
      queryClient.invalidateQueries(['nearby-requests']);
      queryClient.invalidateQueries(['donor-checklist']);
      toast('Health declaration updated', 'success');
      setEditingHealth(false);
    },
    onError: (err) => toast(err.message || 'Update failed', 'error')
  });

  const donationMutation = useMutation({
    mutationFn: (date) => donor.updateLastDonation(date),
    onSuccess: () => {
      queryClient.invalidateQueries(['donor-profile']);
      queryClient.invalidateQueries(['donor-me']);
      queryClient.invalidateQueries(['nearby-requests']);
      toast('Last donation date updated', 'success');
      setEditingDonation(false);
    },
    onError: (err) => toast(err.message || 'Update failed', 'error')
  });

  if (!profile) return null;

  const BLOOD_GROUP_LABELS = {
    A_POSITIVE: 'A+', A_NEGATIVE: 'A-',
    B_POSITIVE: 'B+', B_NEGATIVE: 'B-',
    AB_POSITIVE: 'AB+', AB_NEGATIVE: 'AB-',
    O_POSITIVE: 'O+', O_NEGATIVE: 'O-'
  };

  return (
    <div className="space-y-4">
      {/* Blood Group - Locked */}
      <div className="glass p-6 rounded-2xl">
        <h3 className="font-bold mb-4">Blood Group</h3>
        <div className="flex items-center gap-3">
          <div className="text-3xl font-bold text-crimson">{BLOOD_GROUP_LABELS[profile.bloodGroup]}</div>
          <div className="text-xs text-white/60">Locked after first confirmed donation</div>
        </div>
      </div>

      {/* Health Declaration */}
      <div className="glass p-6 rounded-2xl">
        <div className="flex items-center justify-between mb-4">
          <h3 className="font-bold">Health Declaration</h3>
          {!editingHealth && (
            <button onClick={() => setEditingHealth(true)} className="btn-secondary text-sm">
              Update
            </button>
          )}
        </div>
        <div className={`flex items-start gap-3 p-4 rounded-xl ${
          profile.healthDeclarationOk ? 'bg-green-500/10' : 'bg-gold/10'
        }`}>
          {profile.healthDeclarationOk ? (
            <CheckCircle className="w-5 h-5 text-green-500 flex-shrink-0" />
          ) : (
            <AlertCircle className="w-5 h-5 text-gold flex-shrink-0" />
          )}
          <div className="flex-1">
            <p className="font-medium mb-1">
              {profile.healthDeclarationOk ? 'Confirmed' : 'Not confirmed'}
            </p>
            <p className="text-sm text-white/80">
              {profile.healthDeclarationOk 
                ? 'You meet all health requirements for blood donation'
                : 'Health declaration not confirmed. You will not receive alerts until confirmed.'}
            </p>
          </div>
        </div>
        {editingHealth && (
          <div className="mt-4 space-y-2">
            <button
              onClick={() => healthMutation.mutate(true)}
              disabled={healthMutation.isPending}
              className="w-full btn-primary"
            >
              I confirm I meet all health requirements
            </button>
            <button onClick={() => setEditingHealth(false)} className="w-full btn-secondary">
              Cancel
            </button>
          </div>
        )}
      </div>

      {/* Last Donation */}
      <div className="glass p-6 rounded-2xl">
        <div className="flex items-center justify-between mb-4">
          <h3 className="font-bold">Last Donation</h3>
          {!editingDonation && (
            <button onClick={() => setEditingDonation(true)} className="btn-secondary text-sm">
              Update
            </button>
          )}
        </div>
        <div>
          <div className="text-white/60 text-sm mb-1">Last Donation Date</div>
          <div className="font-medium">{profile.lastDonationDate || 'Never donated'}</div>
          {profile.nextEligibleDate && (
            <div className="mt-2 text-sm">
              <span className="text-white/60">Next eligible: </span>
              <span className="text-gold">{profile.nextEligibleDate}</span>
            </div>
          )}
        </div>
        {editingDonation && (
          <div className="mt-4 space-y-2">
            <input
              type="date"
              value={lastDonationDate}
              onChange={(e) => setLastDonationDate(e.target.value)}
              max={new Date().toISOString().split('T')[0]}
              className="w-full glass px-4 py-2 rounded-xl"
            />
            <div className="flex gap-2">
              <button
                onClick={() => donationMutation.mutate(lastDonationDate)}
                disabled={!lastDonationDate || donationMutation.isPending}
                className="flex-1 btn-primary"
              >
                Save
              </button>
              <button onClick={() => setEditingDonation(false)} className="flex-1 btn-secondary">
                Cancel
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Eligibility Status */}
      <div className="glass p-6 rounded-2xl">
        <h3 className="font-bold mb-4">Eligibility Status</h3>
        {profile.eligibleNow ? (
          <div className="flex items-start gap-3 p-4 rounded-xl bg-green-500/10">
            <CheckCircle className="w-5 h-5 text-green-500 flex-shrink-0" />
            <div>
              <p className="font-medium text-green-500">Eligible to donate</p>
              <p className="text-sm text-white/80 mt-1">You can receive urgent blood requests</p>
            </div>
          </div>
        ) : (
          <div className="space-y-2">
            <div className="flex items-start gap-3 p-4 rounded-xl bg-gold/10">
              <AlertCircle className="w-5 h-5 text-gold flex-shrink-0" />
              <div className="flex-1">
                <p className="font-medium text-gold mb-2">Not currently eligible</p>
                {profile.eligibilityIssues && profile.eligibilityIssues.length > 0 && (
                  <ul className="text-sm text-white/80 space-y-1">
                    {profile.eligibilityIssues.map((issue, i) => (
                      <li key={i}>• {issue}</li>
                    ))}
                  </ul>
                )}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
