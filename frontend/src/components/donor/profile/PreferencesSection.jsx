import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, BellOff } from 'lucide-react';
import { donor } from '../../../lib/api';
import { useToast } from '../../Toast';

export const PreferencesSection = () => {
  const queryClient = useQueryClient();
  const toast = useToast();

  const { data: profile } = useQuery({
    queryKey: ['donor-profile'],
    queryFn: () => donor.getProfile()
  });

  const availabilityMutation = useMutation({
    mutationFn: (available) => donor.updateAvailability(available),
    onSuccess: () => {
      queryClient.invalidateQueries(['donor-profile']);
      toast(profile?.available ? 'Alerts paused' : 'Alerts enabled', 'success');
    },
    onError: (err) => toast(err.message || 'Update failed', 'error')
  });

  if (!profile) return null;

  return (
    <div className="space-y-4">
      {/* Alerts Toggle */}
      <div className="glass p-6 rounded-2xl">
        <div className="flex items-start justify-between gap-4">
          <div className="flex-1">
            <div className="flex items-center gap-2 mb-2">
              {profile.available ? (
                <Bell className="w-5 h-5 text-gold" />
              ) : (
                <BellOff className="w-5 h-5 text-white/40" />
              )}
              <h3 className="font-bold">Receive Urgent Alerts</h3>
            </div>
            <p className="text-sm text-white/80">
              {profile.available 
                ? 'You will receive alerts for urgent blood requests near you'
                : 'Alerts are paused. You will not receive any notifications.'}
            </p>
          </div>
          <button
            onClick={() => availabilityMutation.mutate(!profile.available)}
            disabled={availabilityMutation.isPending}
            className={`px-6 py-2 rounded-full font-medium transition-all ${
              profile.available
                ? 'bg-gold text-midnight'
                : 'glass hover:bg-white/10'
            }`}
          >
            {profile.available ? 'On' : 'Off'}
          </button>
        </div>
      </div>

      {/* Email Alerts - Placeholder */}
      <div className="glass p-6 rounded-2xl opacity-50">
        <h3 className="font-bold mb-2">Email Alerts</h3>
        <p className="text-sm text-white/60">Coming soon: Configure email notification preferences</p>
      </div>

      {/* Quiet Hours - Placeholder */}
      <div className="glass p-6 rounded-2xl opacity-50">
        <h3 className="font-bold mb-2">Quiet Hours</h3>
        <p className="text-sm text-white/60">Coming soon: Set hours when you don't want to be notified</p>
      </div>

      {/* Language - Placeholder */}
      <div className="glass p-6 rounded-2xl opacity-50">
        <h3 className="font-bold mb-2">Language</h3>
        <p className="text-sm text-white/60">Coming soon: Choose your preferred language</p>
      </div>
    </div>
  );
};
