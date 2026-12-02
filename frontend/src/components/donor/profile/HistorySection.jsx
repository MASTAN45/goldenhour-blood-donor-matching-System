import { useQuery } from '@tanstack/react-query';
import { Calendar, Droplets } from 'lucide-react';
import { donor } from '../../../lib/api';
import { formatDate } from '../../../lib/format';

export const HistorySection = () => {
  const { data: donations, isLoading } = useQuery({
    queryKey: ['donor-donations'],
    queryFn: () => donor.getDonations()
  });

  if (isLoading) {
    return (
      <div className="glass p-6 rounded-2xl space-y-3">
        <div className="skeleton h-6 w-48 rounded-xl" />
        <div className="skeleton h-16 rounded-xl" />
      </div>
    );
  }

  const records = Array.isArray(donations) ? donations : [];

  return (
    <div className="space-y-4">
      <div className="glass p-6 rounded-2xl">
        <div className="flex items-center justify-between mb-4">
          <h3 className="font-bold">Donation History</h3>
          <span className="text-xs text-white/60">
            Total verified donations: {records.length}
          </span>
        </div>

        {records.length === 0 ? (
          <p className="text-white/60 text-center py-8">No confirmed donations yet</p>
        ) : (
          <div className="space-y-3">
            {records.map((donation) => (
              <div key={donation.id} className="glass p-4 rounded-xl border border-white/5">
                <div className="flex items-start justify-between gap-4">
                  <div className="flex-1">
                    <div className="font-medium mb-1">{donation.hospitalName}</div>
                    <div className="flex items-center gap-4 text-xs text-white/60">
                      <span className="flex items-center gap-1">
                        <Calendar className="w-3.5 h-3.5" />
                        {donation.donatedAt ? formatDate(donation.donatedAt) : 'Recent'}
                      </span>
                      <span className="flex items-center gap-1">
                        <Droplets className="w-3.5 h-3.5 text-crimson" />
                        {donation.units || 1} unit(s)
                      </span>
                      {donation.notes && <span>• {donation.notes}</span>}
                    </div>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
