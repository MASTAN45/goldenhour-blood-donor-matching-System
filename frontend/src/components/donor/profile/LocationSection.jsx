import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { MapPin, CheckCircle } from 'lucide-react';
import { donor } from '../../../lib/api';
import { useToast } from '../../Toast';
import { LocationPicker } from '../../LocationPicker';
export const LocationSection = () => {
  const [showPicker, setShowPicker] = useState(false);
  const [radius, setRadius] = useState(25);
  const queryClient = useQueryClient();
  const toast = useToast();

  const { data: profile } = useQuery({
    queryKey: ['donor-profile'],
    queryFn: () => donor.getProfile()
  });

  const locationMutation = useMutation({
    mutationFn: ({ lat, lng }) => donor.updateLocation(lat, lng),
    onSuccess: () => {
      queryClient.invalidateQueries(['donor-profile']);
      queryClient.invalidateQueries(['donor-me']);
      queryClient.invalidateQueries(['nearby-requests']);
      queryClient.invalidateQueries(['donor-checklist']);
      toast('Location updated', 'success');
      setShowPicker(false);
    },
    onError: (err) => toast(err.message || 'Failed to update location', 'error')
  });

  const radiusMutation = useMutation({
    mutationFn: (radiusKm) => donor.updateAlertRadius(radiusKm),
    onSuccess: () => {
      queryClient.invalidateQueries(['donor-profile']);
      queryClient.invalidateQueries(['donor-me']);
      toast('Alert radius updated', 'success');
    },
    onError: (err) => toast(err.message || 'Failed to update radius', 'error')
  });

  if (!profile) return null;

  const hasLocation = profile.latitude && profile.longitude;

  return (
    <div className="space-y-4">
      {/* Current Location */}
      <div className="glass p-6 rounded-2xl">
        <h3 className="font-bold mb-4">Your Location</h3>
        {hasLocation ? (
          <div>
            <div className="flex items-start gap-3 p-4 rounded-xl bg-green-500/10 mb-4">
              <CheckCircle className="w-5 h-5 text-green-500 flex-shrink-0" />
              <div className="flex-1">
                <p className="font-medium text-green-500 mb-1">Location set</p>
                <p className="text-xs text-white/60">
                  {profile.latitude.toFixed(6)}, {profile.longitude.toFixed(6)}
                  {profile.city ? ` (${profile.city})` : ''}
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setShowPicker(true)}
              className="btn-secondary w-full min-h-[44px]"
            >
              Update Location
            </button>
          </div>
        ) : (
          <div>
            <p className="text-white/80 text-sm mb-4">
              Share your location to receive alerts for urgent blood requests near you
            </p>
            <button
              type="button"
              onClick={() => setShowPicker(true)}
              className="btn-primary w-full min-h-[44px] flex items-center justify-center gap-2"
            >
              <MapPin className="w-4 h-4" />
              Set Location
            </button>
          </div>
        )}
      </div>

      {/* Alert Radius */}
      {hasLocation && (
        <div className="glass p-6 rounded-2xl">
          <h3 className="font-bold mb-4">Alert Radius</h3>
          <div className="space-y-4">
            <div>
              <div className="flex items-center justify-between mb-2">
                <span className="text-sm text-white/80">Current radius</span>
                <span className="font-bold text-gold">{profile.alertRadiusKm || 25} km</span>
              </div>
              <input
                type="range"
                min="5"
                max="50"
                value={radius || profile.alertRadiusKm || 25}
                onChange={(e) => setRadius(parseInt(e.target.value, 10))}
                className="w-full"
              />
              <div className="flex justify-between text-xs text-white/60 mt-1">
                <span>5 km</span>
                <span>{radius || profile.alertRadiusKm || 25} km</span>
                <span>50 km</span>
              </div>
            </div>
            {(radius !== (profile.alertRadiusKm || 25)) && (
              <button
                type="button"
                onClick={() => radiusMutation.mutate(radius)}
                disabled={radiusMutation.isPending}
                className="btn-primary w-full min-h-[44px]"
              >
                Save Radius
              </button>
            )}
            <p className="text-xs text-white/60">
              You will receive alerts for urgent blood requests within this radius from your location
            </p>
          </div>
        </div>
      )}

      {/* Privacy Note */}
      <div className="glass p-4 rounded-2xl border border-white/10 space-y-2">
        <p className="text-xs text-white/60">
          <strong className="text-white">Privacy:</strong> Your exact coordinates are never shared with hospitals.
          They only see if you are within their requested radius.
        </p>
      </div>

      {/* Modal location picker */}
      {showPicker && (
        <div className="fixed inset-0 bg-midnight/80 backdrop-blur-md z-50 flex items-center justify-center p-4">
          <LocationPicker
            initialLat={profile.latitude}
            initialLng={profile.longitude}
            onSelect={(lat, lng) => locationMutation.mutate({ lat, lng })}
            onCancel={() => setShowPicker(false)}
          />
        </div>
      )}
    </div>
  );
};
