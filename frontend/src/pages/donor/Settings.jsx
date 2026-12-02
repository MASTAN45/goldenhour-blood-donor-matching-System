import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Clock, Compass, Mail, Phone, Check } from 'lucide-react';
import { donor } from '../../lib/api';
import { useToast } from '../../components/Toast';

export const DonorSettings = () => {
  const showToast = useToast();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [settings, setSettings] = useState({
    emailAlertsEnabled: true,
    available: true,
    alertRadiusKm: 15,
    quietHoursStart: '22:00',
    quietHoursEnd: '07:00',
    emergencyContactName: '',
    emergencyContactPhone: '',
  });

  useEffect(() => {
    loadSettings();
  }, []);

  const loadSettings = async () => {
    try {
      setLoading(true);
      const data = await donor.getSettings();
      setSettings({
        emailAlertsEnabled: data.emailAlertsEnabled ?? true,
        available: data.available ?? true,
        alertRadiusKm: data.alertRadiusKm ?? 15,
        quietHoursStart: data.quietHoursStart ? data.quietHoursStart.slice(0, 5) : '22:00',
        quietHoursEnd: data.quietHoursEnd ? data.quietHoursEnd.slice(0, 5) : '07:00',
        emergencyContactName: data.emergencyContactName || '',
        emergencyContactPhone: data.emergencyContactPhone || '',
      });
    } catch (err) {
      showToast('Could not load alert settings', 'error');
    } finally {
      setLoading(false);
    }
  };

  const handleSave = async (e) => {
    e.preventDefault();
    try {
      setSaving(true);
      await donor.updateSettings({
        emailAlertsEnabled: settings.emailAlertsEnabled,
        available: settings.available,
        alertRadiusKm: Number(settings.alertRadiusKm),
        quietHoursStart: settings.quietHoursStart ? `${settings.quietHoursStart}:00` : null,
        quietHoursEnd: settings.quietHoursEnd ? `${settings.quietHoursEnd}:00` : null,
        emergencyContactName: settings.emergencyContactName || null,
        emergencyContactPhone: settings.emergencyContactPhone || null,
      });
      showToast('Settings saved successfully', 'success');
      // P6 fix: navigate back to profile preferences tab after save
      navigate('/donor/profile#preferences');
    } catch (err) {
      showToast(err.message || 'Failed to save settings', 'error');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="p-6 max-w-4xl mx-auto space-y-4">
        <div className="skeleton h-10 w-64 rounded-2xl" />
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3, 4].map(i => <div key={i} className="skeleton h-12 rounded-xl" />)}
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-3xl mx-auto">
      <div className="mb-6">
        <h1 className="text-3xl font-bold tracking-tight">Notification & Alert Settings</h1>
        <p className="text-sm text-white/60 mt-1">
          Configure how and when you receive blood emergency notifications.
        </p>
      </div>

      <form onSubmit={handleSave} className="space-y-6">
        {/* Availability Toggle */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-base font-semibold">Available for Donations</p>
              <p className="text-xs text-white/60 mt-0.5">
                When active, you will receive emergency blood requests nearby.
              </p>
            </div>
            <label className="relative inline-flex items-center cursor-pointer">
              <input
                type="checkbox"
                checked={settings.available}
                onChange={(e) => setSettings({ ...settings, available: e.target.checked })}
                className="sr-only peer"
              />
              <div className="w-11 h-6 bg-white/20 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-teal"></div>
            </label>
          </div>
        </div>

        {/* Email Alerts Toggle */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
          <div className="flex items-center justify-between">
            <div className="flex items-start gap-3">
              <Mail className="w-5 h-5 text-gold flex-shrink-0 mt-0.5" />
              <div>
                <p className="text-base font-semibold">Email Notifications</p>
                <p className="text-xs text-white/60 mt-0.5">
                  Receive verified blood requests and status updates via email.
                </p>
              </div>
            </div>
            <label className="relative inline-flex items-center cursor-pointer">
              <input
                type="checkbox"
                checked={settings.emailAlertsEnabled}
                onChange={(e) => setSettings({ ...settings, emailAlertsEnabled: e.target.checked })}
                className="sr-only peer"
              />
              <div className="w-11 h-6 bg-white/20 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-gold"></div>
            </label>
          </div>
        </div>

        {/* Alert Radius */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
          <div className="flex items-start gap-3">
            <Compass className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
            <div className="flex-1">
              <div className="flex justify-between items-center">
                <p className="text-base font-semibold">Alert Radius</p>
                <span className="text-sm font-bold text-gold">{settings.alertRadiusKm} km</span>
              </div>
              <p className="text-xs text-white/60 mt-0.5">
                Only notify you of blood requests within this distance from your registered location.
              </p>
              <input
                type="range"
                min="5"
                max="50"
                step="5"
                value={settings.alertRadiusKm}
                onChange={(e) => setSettings({ ...settings, alertRadiusKm: Number(e.target.value) })}
                className="w-full mt-4 accent-gold cursor-pointer"
              />
              <div className="flex justify-between text-[11px] text-white/40 mt-1">
                <span>5 km</span>
                <span>25 km</span>
                <span>50 km</span>
              </div>
            </div>
          </div>
        </div>

        {/* Quiet Hours */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
          <div className="flex items-start gap-3">
            <Clock className="w-5 h-5 text-blue-400 flex-shrink-0 mt-0.5" />
            <div className="flex-1">
              <p className="text-base font-semibold">Quiet Hours</p>
              <p className="text-xs text-white/60 mt-0.5">
                Mute non-critical notifications during these hours. Critical requests will still notify you.
              </p>
              <div className="grid grid-cols-2 gap-4 mt-4">
                <div>
                  <label className="text-xs text-white/60 block mb-1">Start Time</label>
                  <input
                    type="time"
                    value={settings.quietHoursStart}
                    onChange={(e) => setSettings({ ...settings, quietHoursStart: e.target.value })}
                    className="w-full input-primary px-3 py-2 text-sm rounded-xl"
                  />
                </div>
                <div>
                  <label className="text-xs text-white/60 block mb-1">End Time</label>
                  <input
                    type="time"
                    value={settings.quietHoursEnd}
                    onChange={(e) => setSettings({ ...settings, quietHoursEnd: e.target.value })}
                    className="w-full input-primary px-3 py-2 text-sm rounded-xl"
                  />
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Emergency Contact */}
        <div className="glass p-6 rounded-3xl border border-white/10 space-y-4">
          <div className="flex items-start gap-3">
            <Phone className="w-5 h-5 text-teal flex-shrink-0 mt-0.5" />
            <div className="flex-1">
              <p className="text-base font-semibold">Emergency Contact Person</p>
              <p className="text-xs text-white/60 mt-0.5">
                Optional contact to notify in case of blood emergency response.
              </p>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 mt-4">
                <div>
                  <label className="text-xs text-white/60 block mb-1">Contact Name</label>
                  <input
                    type="text"
                    placeholder="e.g. Ramesh Kumar"
                    value={settings.emergencyContactName}
                    onChange={(e) => setSettings({ ...settings, emergencyContactName: e.target.value })}
                    className="w-full input-primary px-3 py-2 text-sm rounded-xl"
                  />
                </div>
                <div>
                  <label className="text-xs text-white/60 block mb-1">Contact Phone</label>
                  <input
                    type="tel"
                    placeholder="10-digit mobile number"
                    value={settings.emergencyContactPhone}
                    onChange={(e) => setSettings({ ...settings, emergencyContactPhone: e.target.value })}
                    className="w-full input-primary px-3 py-2 text-sm rounded-xl"
                  />
                </div>
              </div>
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
            Save Alert Settings
          </button>
        </div>
      </form>
    </div>
  );
};
