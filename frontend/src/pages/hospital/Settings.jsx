import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Zap, Check, Mail } from 'lucide-react';
import { hospitals } from '../../lib/api';
import { useToast } from '../../components/Toast';

export const HospitalSettings = () => {
  const showToast = useToast();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [comingSoon, setComingSoon] = useState(false);
  const [settings, setSettings] = useState({
    notifyDonorAccepted: true,
    notifyRequestFilled: true,
    notifyExpiringSoon: true,
    defaultUrgency: 'URGENT',
    quietHoursStart: '',
    quietHoursEnd: '',
  });

  useEffect(() => {
    loadSettings();
  }, []);

  const loadSettings = async () => {
    try {
      setLoading(true);
      const data = await hospitals.getSettings();
      setSettings({
        notifyDonorAccepted: data?.notifyDonorAccepted ?? true,
        notifyRequestFilled: data?.notifyRequestFilled ?? true,
        notifyExpiringSoon: data?.notifyExpiringSoon ?? true,
        defaultUrgency: data?.defaultUrgency || 'URGENT',
        quietHoursStart: data?.quietHoursStart ? String(data.quietHoursStart).substring(0, 5) : '',
        quietHoursEnd: data?.quietHoursEnd ? String(data.quietHoursEnd).substring(0, 5) : '',
      });
    } catch (err) {
      if (err?.status === 404) {
        setComingSoon(true);
      } else {
        showToast(err?.message || 'Could not load hospital settings', 'error');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleSave = async (e) => {
    e.preventDefault();
    try {
      setSaving(true);
      const payload = {
        ...settings,
        quietHoursStart: settings.quietHoursStart ? (settings.quietHoursStart.length === 5 ? `${settings.quietHoursStart}:00` : settings.quietHoursStart) : null,
        quietHoursEnd: settings.quietHoursEnd ? (settings.quietHoursEnd.length === 5 ? `${settings.quietHoursEnd}:00` : settings.quietHoursEnd) : null,
      };
      await hospitals.updateSettings(payload);
      showToast('Hospital settings saved successfully', 'success');
      // P6 fix: navigate back to hospital profile after save
      navigate('/hospital/profile');
    } catch (err) {
      showToast(err.message || 'Failed to save settings', 'error');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="p-4 md:p-6 max-w-2xl mx-auto space-y-4">
        <div className="skeleton h-10 w-48 rounded-2xl" />
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3].map(i => <div key={i} className="skeleton h-12 rounded-xl" />)}
        </div>
      </div>
    );
  }

  if (comingSoon) {
    return (
      <div className="p-4 md:p-6 max-w-2xl mx-auto space-y-6">
        <div className="glass p-8 rounded-3xl border border-white/10 text-center space-y-3">
          <h2 className="text-xl font-bold text-white">This section is coming soon</h2>
          <p className="text-sm text-white/60">Notification and dispatch settings are being finalized for your hospital account.</p>
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-2xl mx-auto space-y-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Notification & Dispatch Settings</h1>
        <p className="text-sm text-white/60 mt-1">
          Configure real-time alerts and default request urgency levels for your facility.
        </p>
      </div>

      <form onSubmit={handleSave} className="space-y-6">
        {/* Email Alert Toggles */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-5">
          <div className="flex items-center gap-2 pb-3 border-b border-white/10">
            <Mail className="w-5 h-5 text-gold" />
            <h2 className="text-base font-semibold text-white">Email & Dispatch Notifications</h2>
          </div>

          {/* Toggle 1: Donor Accepted */}
          <div className="flex items-center justify-between gap-4">
            <div>
              <p className="text-sm font-semibold text-white">Donor Acceptance Alerts</p>
              <p className="text-xs text-white/60 mt-0.5">
                Notify hospital coordinator immediately when an eligible donor accepts your request.
              </p>
            </div>
            <label className="relative inline-flex items-center cursor-pointer flex-shrink-0">
              <input
                type="checkbox"
                checked={settings.notifyDonorAccepted}
                onChange={(e) => setSettings({ ...settings, notifyDonorAccepted: e.target.checked })}
                className="sr-only peer"
              />
              <div className="w-11 h-6 bg-white/20 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-teal"></div>
            </label>
          </div>

          {/* Toggle 2: Request Filled */}
          <div className="flex items-center justify-between gap-4">
            <div>
              <p className="text-sm font-semibold text-white">Request Filled Notifications</p>
              <p className="text-xs text-white/60 mt-0.5">
                Receive confirmation email when all required blood units have been fulfilled.
              </p>
            </div>
            <label className="relative inline-flex items-center cursor-pointer flex-shrink-0">
              <input
                type="checkbox"
                checked={settings.notifyRequestFilled}
                onChange={(e) => setSettings({ ...settings, notifyRequestFilled: e.target.checked })}
                className="sr-only peer"
              />
              <div className="w-11 h-6 bg-white/20 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-teal"></div>
            </label>
          </div>

          {/* Toggle 3: Expiring Soon */}
          <div className="flex items-center justify-between gap-4">
            <div>
              <p className="text-sm font-semibold text-white">Expiration Warnings</p>
              <p className="text-xs text-white/60 mt-0.5">
                Alert coordinator when an unfilled critical or urgent request is within 1 hour of expiry.
              </p>
            </div>
            <label className="relative inline-flex items-center cursor-pointer flex-shrink-0">
              <input
                type="checkbox"
                checked={settings.notifyExpiringSoon}
                onChange={(e) => setSettings({ ...settings, notifyExpiringSoon: e.target.checked })}
                className="sr-only peer"
              />
              <div className="w-11 h-6 bg-white/20 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-teal"></div>
            </label>
          </div>
        </div>

        {/* Default Urgency */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
          <div className="flex items-center gap-2 pb-3 border-b border-white/10">
            <Zap className="w-5 h-5 text-crimson" />
            <h2 className="text-base font-semibold text-white">Default Request Urgency</h2>
          </div>

          <p className="text-xs text-white/60">
            Pre-select this urgency tier whenever staff opens the New Blood Request form:
          </p>

          <div className="grid grid-cols-3 gap-3">
            {[
              { id: 'CRITICAL', label: 'Critical', desc: 'Life-threatening (2h)' },
              { id: 'URGENT', label: 'Urgent', desc: 'Standard emergency (6h)' },
              { id: 'ROUTINE', label: 'Routine', desc: 'Scheduled need (24h)' },
            ].map(tier => {
              const selected = settings.defaultUrgency === tier.id;
              return (
                <button
                  key={tier.id}
                  type="button"
                  onClick={() => setSettings({ ...settings, defaultUrgency: tier.id })}
                  className={`p-3 rounded-2xl text-left border transition-all ${
                    selected
                      ? 'bg-gold/15 border-gold text-white font-medium shadow-md'
                      : 'border-white/10 text-white/70 hover:bg-white/5'
                  }`}
                >
                  <p className="text-sm font-bold">{tier.label}</p>
                  <p className="text-[11px] text-white/50 mt-0.5">{tier.desc}</p>
                </button>
              );
            })}
          </div>
        </div>

        {/* Quiet Hours */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
          <div className="flex items-center gap-2 pb-3 border-b border-white/10">
            <h2 className="text-base font-semibold text-white">Facility Quiet Hours</h2>
          </div>

          <p className="text-xs text-white/60">
            During quiet hours, routine notifications are muted. Critical and urgent blood request alerts will still dispatch.
          </p>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-1">
            <div>
              <label className="text-xs text-white/60 block mb-1.5">Quiet Hours Start</label>
              <input
                type="time"
                value={settings.quietHoursStart}
                onChange={(e) => setSettings({ ...settings, quietHoursStart: e.target.value })}
                className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
              />
            </div>
            <div>
              <label className="text-xs text-white/60 block mb-1.5">Quiet Hours End</label>
              <input
                type="time"
                value={settings.quietHoursEnd}
                onChange={(e) => setSettings({ ...settings, quietHoursEnd: e.target.value })}
                className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
              />
            </div>
          </div>
        </div>

        {/* Submit */}
        <div className="flex justify-end pt-2">
          <button
            type="submit"
            disabled={saving}
            className="btn-primary flex items-center gap-2 px-6 py-2.5 rounded-2xl text-sm font-semibold"
          >
            {saving ? (
              <span className="animate-spin w-4 h-4 border-2 border-midnight border-t-transparent rounded-full" />
            ) : (
              <Check className="w-4 h-4" />
            )}
            Save Hospital Settings
          </button>
        </div>
      </form>
    </div>
  );
};
